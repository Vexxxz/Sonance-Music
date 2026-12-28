package vex.sonance.app.ui.screens.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import java.net.URLDecoder
import java.net.URLEncoder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.MiniPlayerBottomSpacing
import vex.sonance.app.constants.MiniPlayerHeight
import vex.sonance.app.constants.NavigationBarHeight
import vex.sonance.app.constants.PauseSearchHistoryKey
import vex.sonance.app.db.entities.SearchHistory
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.models.ItemsPage
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.playback.queues.ListQueue
import vex.sonance.app.playback.queues.YouTubeQueue
import vex.sonance.app.ui.component.EmptyPlaceholder
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.MenuState
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.shimmer.ListItemPlaceHolder
import vex.sonance.app.ui.component.shimmer.ShimmerHost
import vex.sonance.app.ui.menu.YouTubeAlbumMenu
import vex.sonance.app.ui.menu.YouTubeArtistMenu
import vex.sonance.app.ui.menu.YouTubePlaylistMenu
import vex.sonance.app.ui.menu.YouTubeSongMenu
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.viewmodels.OnlineSearchViewModel
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.YouTube.SearchFilter.Companion.FILTER_ALBUM
import vex.sonance.innertube.YouTube.SearchFilter.Companion.FILTER_ARTIST
import vex.sonance.innertube.YouTube.SearchFilter.Companion.FILTER_FEATURED_PLAYLIST
import vex.sonance.innertube.YouTube.SearchFilter.Companion.FILTER_SONG
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.WatchEndpoint
import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.pages.SearchSummary
import vex.sonance.innertube.pages.SearchSummaryPage

@Composable
fun OnlineSearchResult(
  navController: NavController,
  viewModel: OnlineSearchViewModel = hiltViewModel(),
  pureBlack: Boolean = false,
) {
  val database = LocalDatabase.current
  val menuState = LocalMenuState.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val haptic = LocalHapticFeedback.current
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

  val coroutineScope = rememberCoroutineScope()
  val lazyListState = rememberLazyListState()
  val focusManager = LocalFocusManager.current
  val focusRequester = remember { FocusRequester() }
  val keyboardController = LocalSoftwareKeyboardController.current
  val pauseSearchHistory by rememberPreference(PauseSearchHistoryKey, defaultValue = false)

  var isSearchFocused by remember { mutableStateOf(false) }

  val encodedQuery = navController.currentBackStackEntry?.arguments?.getString("query") ?: ""
  val decodedQuery = remember(encodedQuery) { decodeSearchArgument(encodedQuery) }

  var query by
    rememberSaveable(stateSaver = TextFieldValue.Saver) {
      mutableStateOf(TextFieldValue(decodedQuery, TextRange(decodedQuery.length)))
    }

  val dismissSearchOverlay: () -> Unit = {
    isSearchFocused = false
    query = TextFieldValue(decodedQuery, TextRange(decodedQuery.length))
    focusManager.clearFocus(force = true)
    keyboardController?.hide()
  }

  BackHandler(enabled = isSearchFocused, onBack = dismissSearchOverlay)

  val onSearch =
    rememberOnlineSearchSubmitHandler(
      decodedQuery = decodedQuery,
      pauseSearchHistory = pauseSearchHistory,
      navController = navController,
      focusManager = focusManager,
      keyboardController = keyboardController,
      coroutineScope = coroutineScope,
      database = database,
      onDeactivate = { isSearchFocused = false },
    )

  OnlineSearchInputEffects(
    decodedQuery = decodedQuery,
    lazyListState = lazyListState,
    focusManager = focusManager,
    keyboardController = keyboardController,
    onReset = {
      isSearchFocused = false
      query = TextFieldValue(decodedQuery, TextRange(decodedQuery.length))
    },
  )

  val searchFilter by viewModel.filter.collectAsState()
  val searchSummary = viewModel.summaryPage
  val itemsPage by
    remember(searchFilter) {
      derivedStateOf { searchFilter?.value?.let { viewModel.viewStateMap[it] } }
    }

  val filterChips = remember {
    listOf(
      null to "Semua",
      FILTER_SONG to "Lagu",
      FILTER_ARTIST to "Artis",
      FILTER_ALBUM to "Album",
      FILTER_FEATURED_PLAYLIST to "Playlist",
    )
  }

  OnlineSearchResultLayout(
    pureBlack = pureBlack,
    query = query,
    isSearchFocused = isSearchFocused,
    focusRequester = focusRequester,
    filterChips = filterChips,
    searchFilter = searchFilter,
    searchSummary = searchSummary,
    itemsPage = itemsPage,
    lazyListState = lazyListState,
    mediaMetadata = mediaMetadata,
    isPlaying = isPlaying,
    playerConnection = playerConnection,
    navController = navController,
    menuState = menuState,
    haptic = haptic,
    coroutineScope = coroutineScope,
    onQueryChange = { query = it },
    onActivateFocus = {
      isSearchFocused = true
      focusRequester.requestFocus()
      keyboardController?.show()
    },
    onFocusGained = { isSearchFocused = true },
    onBackClick = { if (isSearchFocused) dismissSearchOverlay() else navController.navigateUp() },
    onClearClick = {
      query = TextFieldValue("")
      isSearchFocused = true
      focusRequester.requestFocus()
      keyboardController?.show()
    },
    onSubmitSearch = {
      focusManager.clearFocus(force = true)
      keyboardController?.hide()
      isSearchFocused = false
      onSearch(query.text)
    },
    onSelectFilter = { filterItem ->
      if (searchFilter != filterItem) {
        viewModel.filter.value = filterItem
        coroutineScope.launch { lazyListState.scrollToItem(0) }
      }
    },
    onSummarySelectFilter = { viewModel.filter.value = it },
    onLoadMore = viewModel::loadMore,
    onSearch = onSearch,
    onDismissOverlay = dismissSearchOverlay,
  )
}

@Composable
private fun OnlineSearchResultLayout(
  pureBlack: Boolean,
  query: TextFieldValue,
  isSearchFocused: Boolean,
  focusRequester: FocusRequester,
  filterChips: List<Pair<YouTube.SearchFilter?, String>>,
  searchFilter: YouTube.SearchFilter?,
  searchSummary: SearchSummaryPage?,
  itemsPage: ItemsPage?,
  lazyListState: androidx.compose.foundation.lazy.LazyListState,
  mediaMetadata: MediaMetadata?,
  isPlaying: Boolean,
  playerConnection: PlayerConnection,
  navController: NavController,
  menuState: MenuState,
  haptic: HapticFeedback,
  coroutineScope: CoroutineScope,
  onQueryChange: (TextFieldValue) -> Unit,
  onActivateFocus: () -> Unit,
  onFocusGained: () -> Unit,
  onBackClick: () -> Unit,
  onClearClick: () -> Unit,
  onSubmitSearch: () -> Unit,
  onSelectFilter: (YouTube.SearchFilter?) -> Unit,
  onSummarySelectFilter: (YouTube.SearchFilter) -> Unit,
  onLoadMore: () -> Unit,
  onSearch: (String) -> Unit,
  onDismissOverlay: () -> Unit,
) {
  val colors = SonanceStageTokens.colors

  Column(
    modifier =
      Modifier
        .fillMaxSize()
        .background(if (pureBlack) Color.Black else colors.canvas)
        .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
  ) {
    OnlineSearchBarCapsule(
      query = query,
      isSearchFocused = isSearchFocused,
      focusRequester = focusRequester,
      onQueryChange = onQueryChange,
      onCapsuleClick = onActivateFocus,
      onFocusGained = onFocusGained,
      onBackClick = onBackClick,
      onClearClick = onClearClick,
      onSubmitSearch = onSubmitSearch,
      onEscape = onDismissOverlay,
    )

    if (!isSearchFocused) {
      OnlineSearchFilterRow(
        filterChips = filterChips,
        selectedFilter = searchFilter,
        onSelectFilter = onSelectFilter,
      )
    }

    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      OnlineSearchResultsList(
        lazyListState = lazyListState,
        searchFilter = searchFilter,
        searchSummary = searchSummary,
        itemsPage = itemsPage,
        queryText = query.text,
        mediaMetadata = mediaMetadata,
        isPlaying = isPlaying,
        playerConnection = playerConnection,
        navController = navController,
        menuState = menuState,
        haptic = haptic,
        coroutineScope = coroutineScope,
        onSelectFilter = onSummarySelectFilter,
        onLoadMore = onLoadMore,
      )

      if (isSearchFocused) {
        OnlineSearchScreen(
          query = query.text,
          onQueryChange = onQueryChange,
          navController = navController,
          onSearch = onSearch,
          onDismiss = onDismissOverlay,
          pureBlack = pureBlack,
        )
      }
    }
  }
}

@Composable
private fun rememberOnlineSearchSubmitHandler(
  decodedQuery: String,
  pauseSearchHistory: Boolean,
  navController: NavController,
  focusManager: androidx.compose.ui.focus.FocusManager,
  keyboardController: androidx.compose.ui.platform.SoftwareKeyboardController?,
  coroutineScope: CoroutineScope,
  database: vex.sonance.app.db.MusicDatabase,
  onDeactivate: () -> Unit,
): (String) -> Unit =
  remember(decodedQuery) {
    { searchQuery ->
      if (searchQuery.isNotEmpty()) {
        onDeactivate()
        focusManager.clearFocus(force = true)
        keyboardController?.hide()

        navController.navigate("search/${URLEncoder.encode(searchQuery.trim(), "UTF-8")}") {
          popUpTo("search/${URLEncoder.encode(decodedQuery, "UTF-8")}") { inclusive = true }

          if (!pauseSearchHistory) {
            coroutineScope.launch(Dispatchers.IO) {
              database.query { insert(SearchHistory(query = searchQuery)) }
            }
          }
        }
      }
    }
  }

@Composable
private fun OnlineSearchInputEffects(
  decodedQuery: String,
  lazyListState: androidx.compose.foundation.lazy.LazyListState,
  focusManager: androidx.compose.ui.focus.FocusManager,
  keyboardController: androidx.compose.ui.platform.SoftwareKeyboardController?,
  onReset: () -> Unit,
) {
  LaunchedEffect(decodedQuery) {
    onReset()
    focusManager.clearFocus(force = true)
    keyboardController?.hide()
    delay(200)
    keyboardController?.hide()
  }

  val isListDragging by lazyListState.interactionSource.collectIsDraggedAsState()
  LaunchedEffect(isListDragging) {
    if (isListDragging) {
      focusManager.clearFocus(force = true)
      keyboardController?.hide()
    }
  }
}

@Composable
private fun OnlineSearchResultsList(
  lazyListState: androidx.compose.foundation.lazy.LazyListState,
  searchFilter: YouTube.SearchFilter?,
  searchSummary: SearchSummaryPage?,
  itemsPage: ItemsPage?,
  queryText: String,
  mediaMetadata: MediaMetadata?,
  isPlaying: Boolean,
  playerConnection: PlayerConnection,
  navController: NavController,
  menuState: MenuState,
  haptic: HapticFeedback,
  coroutineScope: CoroutineScope,
  onSelectFilter: (YouTube.SearchFilter) -> Unit,
  onLoadMore: () -> Unit,
) {
  LaunchedEffect(lazyListState) {
    snapshotFlow { lazyListState.layoutInfo.visibleItemsInfo.any { it.key == "loading" } }
      .collect { shouldLoadMore ->
        if (shouldLoadMore) onLoadMore()
      }
  }

  LazyColumn(
    state = lazyListState,
    modifier = Modifier.fillMaxSize(),
    contentPadding =
      PaddingValues(
        start = 18.dp,
        end = 18.dp,
        top = 10.dp,
        bottom = MiniPlayerHeight + MiniPlayerBottomSpacing + NavigationBarHeight + 28.dp,
      ),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    if (searchFilter == null) {
      onlineSearchSummaryContent(
        searchSummary = searchSummary,
        queryText = queryText,
        mediaMetadata = mediaMetadata,
        isPlaying = isPlaying,
        playerConnection = playerConnection,
        navController = navController,
        menuState = menuState,
        haptic = haptic,
        onSelectFilter = onSelectFilter,
      )
    } else {
      onlineSearchFilteredContent(
        itemsPage = itemsPage,
        queryText = queryText,
        mediaMetadata = mediaMetadata,
        isPlaying = isPlaying,
        playerConnection = playerConnection,
        navController = navController,
        menuState = menuState,
        haptic = haptic,
        coroutineScope = coroutineScope,
      )
    }
  }
}

@Composable
private fun OnlineSearchBarCapsule(
  query: TextFieldValue,
  isSearchFocused: Boolean,
  focusRequester: FocusRequester,
  onQueryChange: (TextFieldValue) -> Unit,
  onCapsuleClick: () -> Unit,
  onFocusGained: () -> Unit,
  onBackClick: () -> Unit,
  onClearClick: () -> Unit,
  onSubmitSearch: () -> Unit,
  onEscape: () -> Unit,
) {
  val colors = SonanceStageTokens.colors

  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 8.dp)
        .height(54.dp)
        .clip(SonanceStageTokens.shapes.sleeve)
        .background(colors.elevated, SonanceStageTokens.shapes.sleeve)
        .border(
          if (isSearchFocused) 1.8.dp else 1.dp,
          if (isSearchFocused) colors.accent else colors.borderStrong,
          SonanceStageTokens.shapes.sleeve,
        )
        .clickable(onClick = onCapsuleClick)
        .padding(horizontal = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    StageKeyButton(
      contentDescription = stringResource(R.string.dismiss),
      onClick = onBackClick,
      size = 38.dp,
      shape = SonanceStageTokens.shapes.control,
    ) {
      Icon(
        painter = painterResource(R.drawable.arrow_back),
        contentDescription = null,
        modifier = Modifier.size(18.dp),
      )
    }

    Box(
      modifier = Modifier.weight(1f),
      contentAlignment = Alignment.CenterStart,
    ) {
      if (query.text.isEmpty()) {
        Text(
          text = "Cari lagu, artis, atau album...",
          style = SonanceStageTokens.type.body,
          color = colors.inkMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier =
          Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .onFocusChanged { focusState -> if (focusState.isFocused) onFocusGained() }
            .onPreviewKeyEvent { keyEvent ->
              if (keyEvent.type == KeyEventType.KeyUp && keyEvent.key == Key.Escape) {
                onEscape()
                true
              } else {
                false
              }
            },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSubmitSearch() }),
        textStyle = SonanceStageTokens.type.body.copy(color = colors.inkPrimary),
        cursorBrush = SolidColor(colors.accent),
      )
    }

    if (query.text.isNotEmpty()) {
      StageKeyButton(
        contentDescription = "Clear",
        onClick = onClearClick,
        size = 36.dp,
        shape = SonanceStageTokens.shapes.tag,
      ) {
        Icon(
          painter = painterResource(R.drawable.close),
          contentDescription = null,
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}

@Composable
private fun OnlineSearchFilterRow(
  filterChips: List<Pair<YouTube.SearchFilter?, String>>,
  selectedFilter: YouTube.SearchFilter?,
  onSelectFilter: (YouTube.SearchFilter?) -> Unit,
) {
  LazyRow(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
  ) {
    items(
      items = filterChips,
      key = { it.second },
      contentType = { "filter_tab" },
    ) { (filterItem, label) ->
      val isSelected = selectedFilter == filterItem
      StageActionButton(
        label = label,
        onClick = { onSelectFilter(filterItem) },
        tone = if (isSelected) StageButtonTone.Primary else StageButtonTone.Secondary,
        minHeight = 36.dp,
        shape = SonanceStageTokens.shapes.tag,
      )
    }
  }
}

private fun LazyListScope.onlineSearchSummaryContent(
  searchSummary: SearchSummaryPage?,
  queryText: String,
  mediaMetadata: MediaMetadata?,
  isPlaying: Boolean,
  playerConnection: PlayerConnection,
  navController: NavController,
  menuState: MenuState,
  haptic: HapticFeedback,
  onSelectFilter: (YouTube.SearchFilter) -> Unit,
) {
  if (searchSummary == null) {
    item(key = "skeleton_top") { SonanceSearchSkeleton() }
    return
  }

  val summaries = searchSummary.summaries
  val topItem = resolveTopResultItem(summaries)

  if (topItem != null) {
    item(key = "section_top_result", contentType = "top_result") {
      val isTopItemActive =
        when (topItem) {
          is SongItem -> mediaMetadata?.id == topItem.id
          is AlbumItem -> mediaMetadata?.album?.id == topItem.id
          else -> false
        }
      SonanceTopResultCard(
        item = topItem,
        isActive = isTopItemActive,
        isPlaying = isPlaying,
        onPlayClick = {
          handleTopItemPlayClick(topItem, mediaMetadata, playerConnection, navController)
        },
        onCardClick = {
          handleTopItemCardClick(topItem, mediaMetadata, playerConnection, navController)
        },
      )
    }
  }

  val popularSongs =
    extractSummaryItems<SongItem>(summaries, "Songs", "Lagu")
      .filter { it.id != (topItem as? SongItem)?.id }
      .distinctBy { it.id }
      .take(4)
  if (popularSongs.isNotEmpty()) {
    summarySongsSection(
      popularSongs = popularSongs,
      queryText = queryText,
      mediaMetadata = mediaMetadata,
      isPlaying = isPlaying,
      playerConnection = playerConnection,
      navController = navController,
      menuState = menuState,
      haptic = haptic,
      onSeeAllClick = { onSelectFilter(FILTER_SONG) },
    )
  }

  val albums =
    extractSummaryItems<AlbumItem>(summaries, "Albums", "Album").distinctBy { it.id }.take(8)
  if (albums.isNotEmpty()) {
    summaryCarouselSection(
      "header_albums",
      "row_albums",
      "Album & Single",
      { onSelectFilter(FILTER_ALBUM) },
      12.dp,
    ) {
      items(albums, key = { it.id }, contentType = { "album_card" }) { album ->
        SonanceSearchResultAlbumCard(
          album = album,
          onClick = { navController.navigate("album/${album.id}") },
        )
      }
    }
  }

  val artists =
    extractSummaryItems<ArtistItem>(summaries, "Artists", "Artis")
      .filter { it.id != (topItem as? ArtistItem)?.id }
      .distinctBy { it.id }
      .take(8)
  if (artists.isNotEmpty()) {
    summaryCarouselSection(
      "header_artists",
      "row_artists",
      "Artis Terkait",
      { onSelectFilter(FILTER_ARTIST) },
      14.dp,
    ) {
      items(artists, key = { it.id }, contentType = { "artist_card" }) { artist ->
        SonanceSearchResultArtistCard(
          artist = artist,
          onClick = { navController.navigate("artist/${artist.id}") },
        )
      }
    }
  }

  val playlistSummary = summaries.firstOrNull { it.title.contains("playlist", ignoreCase = true) }
  val playlists =
    (playlistSummary?.items?.filterIsInstance<PlaylistItem>()
        ?: summaries.flatMap { it.items }.filterIsInstance<PlaylistItem>())
      .distinctBy { it.id }
      .take(8)
  if (playlists.isNotEmpty()) {
    summaryCarouselSection("header_playlists", "row_playlists", "Playlist Terkait", null, 12.dp) {
      items(playlists, key = { it.id }, contentType = { "playlist_card" }) { playlist ->
        SonanceSearchResultPlaylistCard(
          playlist = playlist,
          onClick = { navController.navigate("online_playlist/${playlist.id}") },
        )
      }
    }
  }

  if (summaries.isEmpty()) {
    item {
      Box(modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        EmptyPlaceholder(
          icon = R.drawable.search,
          text = stringResource(R.string.no_results_found),
        )
      }
    }
  }
}

private fun LazyListScope.summarySongsSection(
  popularSongs: List<SongItem>,
  queryText: String,
  mediaMetadata: MediaMetadata?,
  isPlaying: Boolean,
  playerConnection: PlayerConnection,
  navController: NavController,
  menuState: MenuState,
  haptic: HapticFeedback,
  onSeeAllClick: () -> Unit,
) {
  item(key = "header_popular_songs") {
    SearchSectionHeader(title = "Lagu Populer", onSeeAllClick = onSeeAllClick)
  }
  itemsIndexed(
    items = popularSongs,
    key = { _, song -> "popular_${song.id}" },
    contentType = { _, _ -> "popular_song" },
  ) { index, song ->
    SonanceSearchResultSongItem(
      song = song,
      index = index + 1,
      isActive = mediaMetadata?.id == song.id,
      isPlaying = isPlaying,
      onClick = {
        playOrToggleSongList(
          song = song,
          songList = popularSongs,
          startIndex = index,
          queueTitle = queryText,
          activeSongId = mediaMetadata?.id,
          playerConnection = playerConnection,
        )
      },
      onMoreClick = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        menuState.show {
          YouTubeSongMenu(
            song = song,
            navController = navController,
            onDismiss = menuState::dismiss,
          )
        }
      },
    )
  }
}

private fun LazyListScope.summaryCarouselSection(
  headerKey: String,
  rowKey: String,
  title: String,
  onSeeAllClick: (() -> Unit)?,
  spacing: androidx.compose.ui.unit.Dp,
  rowContent: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
  item(key = headerKey) { SearchSectionHeader(title = title, onSeeAllClick = onSeeAllClick) }
  item(key = rowKey) {
    LazyRow(
      horizontalArrangement = Arrangement.spacedBy(spacing),
      contentPadding = PaddingValues(horizontal = 2.dp),
      content = rowContent,
    )
  }
}

private fun LazyListScope.onlineSearchFilteredContent(
  itemsPage: ItemsPage?,
  queryText: String,
  mediaMetadata: MediaMetadata?,
  isPlaying: Boolean,
  playerConnection: PlayerConnection,
  navController: NavController,
  menuState: MenuState,
  haptic: HapticFeedback,
  coroutineScope: CoroutineScope,
) {
  if (itemsPage == null) {
    item { SonanceSearchSkeleton() }
    return
  }

  val filteredItems = itemsPage.items.distinctBy { it.id }
  if (filteredItems.isEmpty()) {
    item {
      Box(modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        EmptyPlaceholder(
          icon = R.drawable.search,
          text = stringResource(R.string.no_results_found),
        )
      }
    }
    return
  }

  itemsIndexed(
    items = filteredItems,
    key = { index, item -> "filtered_${item.id}_$index" },
    contentType = { _, item -> item::class.simpleName },
  ) { index, item ->
    when (item) {
      is SongItem ->
        SonanceSearchResultSongItem(
          song = item,
          index = index + 1,
          isActive = mediaMetadata?.id == item.id,
          isPlaying = isPlaying,
          onClick = {
            val allSongs = itemsPage.items.filterIsInstance<SongItem>()
            if (item.id == mediaMetadata?.id) {
              playerConnection.togglePlayPause()
            } else if (allSongs.size > 1) {
              val startIndex = allSongs.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
              playerConnection.playQueue(
                ListQueue(
                  title = queryText,
                  items = allSongs.map { it.toMediaItem() },
                  startIndex = startIndex,
                  preloadItem = item.toMediaMetadata(),
                )
              )
            } else {
              playerConnection.playQueue(YouTubeQueue.radio(item.toMediaMetadata()))
            }
          },
          onMoreClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            menuState.show {
              YouTubeSongMenu(
                song = item,
                navController = navController,
                onDismiss = menuState::dismiss,
              )
            }
          },
        )
      is ArtistItem ->
        SonanceSearchResultArtistRow(
          artist = item,
          onClick = { navController.navigate("artist/${item.id}") },
          onMoreClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            menuState.show { YouTubeArtistMenu(artist = item, onDismiss = menuState::dismiss) }
          },
        )
      is AlbumItem ->
        SonanceSearchResultAlbumRow(
          album = item,
          onClick = { navController.navigate("album/${item.id}") },
          onMoreClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            menuState.show {
              YouTubeAlbumMenu(
                albumItem = item,
                navController = navController,
                onDismiss = menuState::dismiss,
              )
            }
          },
        )
      is PlaylistItem ->
        SonanceSearchResultPlaylistRow(
          playlist = item,
          onClick = { navController.navigate("online_playlist/${item.id}") },
          onMoreClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            menuState.show {
              YouTubePlaylistMenu(
                playlist = item,
                coroutineScope = coroutineScope,
                onDismiss = menuState::dismiss,
              )
            }
          },
        )
    }
  }

  if (itemsPage.continuation != null) {
    item(key = "loading") { ShimmerHost { repeat(3) { ListItemPlaceHolder() } } }
  }
}

@Composable
private fun SearchSectionHeader(
  title: String,
  onSeeAllClick: (() -> Unit)? = null,
) {
  val colors = SonanceStageTokens.colors

  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = title,
      style = SonanceStageTokens.type.sectionTitle,
      color = colors.inkPrimary,
    )
    if (onSeeAllClick != null) {
      StageActionButton(
        label = "Lihat Semua",
        onClick = onSeeAllClick,
        tone = StageButtonTone.Ghost,
        minHeight = 34.dp,
        shape = SonanceStageTokens.shapes.tag,
      )
    }
  }
}

private fun decodeSearchArgument(encodedQuery: String): String =
  try {
    URLDecoder.decode(encodedQuery, "UTF-8")
  } catch (_: Exception) {
    encodedQuery
  }

private fun resolveTopResultItem(summaries: List<SearchSummary>): YTItem? {
  val topSummary = summaries.firstOrNull {
    it.title.equals("Top result", ignoreCase = true) ||
      it.title.equals("Hasil teratas", ignoreCase = true)
  }
  return topSummary?.items?.firstOrNull() ?: summaries.firstOrNull()?.items?.firstOrNull()
}

private inline fun <reified T : YTItem> extractSummaryItems(
  summaries: List<SearchSummary>,
  vararg matchingTitles: String,
): List<T> {
  val section = summaries.firstOrNull { summary ->
    matchingTitles.any { summary.title.equals(it, ignoreCase = true) }
  }
  return section?.items?.filterIsInstance<T>()
    ?: summaries.flatMap { it.items }.filterIsInstance<T>()
}

private fun handleTopItemPlayClick(
  item: YTItem,
  mediaMetadata: MediaMetadata?,
  playerConnection: PlayerConnection,
  navController: NavController,
) {
  when (item) {
    is SongItem -> playOrToggleSingleSong(item, mediaMetadata?.id, playerConnection)
    is ArtistItem -> navController.navigate("artist/${item.id}")
    is AlbumItem -> navController.navigate("album/${item.id}")
    is PlaylistItem -> navController.navigate("online_playlist/${item.id}")
  }
}

private fun handleTopItemCardClick(
  item: YTItem,
  mediaMetadata: MediaMetadata?,
  playerConnection: PlayerConnection,
  navController: NavController,
) {
  when (item) {
    is SongItem -> playOrToggleSingleSong(item, mediaMetadata?.id, playerConnection)
    is ArtistItem -> navController.navigate("artist/${item.id}")
    is AlbumItem -> navController.navigate("album/${item.id}")
    is PlaylistItem -> navController.navigate("online_playlist/${item.id}")
  }
}

private fun playOrToggleSingleSong(
  song: SongItem,
  activeSongId: String?,
  playerConnection: PlayerConnection,
) {
  if (song.id == activeSongId) {
    playerConnection.togglePlayPause()
  } else {
    playerConnection.playQueue(YouTubeQueue.radio(song.toMediaMetadata()))
  }
}

private fun playOrToggleSongList(
  song: SongItem,
  songList: List<SongItem>,
  startIndex: Int,
  queueTitle: String,
  activeSongId: String?,
  playerConnection: PlayerConnection,
) {
  if (song.id == activeSongId) {
    playerConnection.togglePlayPause()
  } else {
    playerConnection.playQueue(
      ListQueue(
        title = queueTitle,
        items = songList.map { it.toMediaItem() },
        startIndex = startIndex,
        preloadItem = song.toMediaMetadata(),
      )
    )
  }
}
