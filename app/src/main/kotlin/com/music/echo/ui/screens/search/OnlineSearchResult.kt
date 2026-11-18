package echo.music.iad1tya.ui.screens.search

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_ALBUM
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_ARTIST
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_FEATURED_PLAYLIST
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_SONG
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.models.YTItem
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.MiniPlayerBottomSpacing
import echo.music.iad1tya.constants.MiniPlayerHeight
import echo.music.iad1tya.constants.NavigationBarHeight
import echo.music.iad1tya.constants.PauseSearchHistoryKey
import echo.music.iad1tya.db.entities.SearchHistory
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.ui.component.EmptyPlaceholder
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.PlayingIndicator
import echo.music.iad1tya.ui.component.shimmer.ListItemPlaceHolder
import echo.music.iad1tya.ui.component.shimmer.ShimmerHost
import echo.music.iad1tya.ui.menu.YouTubeAlbumMenu
import echo.music.iad1tya.ui.menu.YouTubeArtistMenu
import echo.music.iad1tya.ui.menu.YouTubePlaylistMenu
import echo.music.iad1tya.ui.menu.YouTubeSongMenu
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.ui.theme.SonanceShapes
import echo.music.iad1tya.ui.component.reactiveTouchLoop
import echo.music.iad1tya.utils.rememberPreference
import echo.music.iad1tya.viewmodels.OnlineSearchViewModel
import java.net.URLDecoder
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun OnlineSearchResult(
  navController: NavController,
  viewModel: OnlineSearchViewModel = hiltViewModel(),
  pureBlack: Boolean = false
) {
  val database = LocalDatabase.current
  val menuState = LocalMenuState.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val haptic = LocalHapticFeedback.current
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
  val palette = LocalSonancePalette.current

  val coroutineScope = rememberCoroutineScope()
  val lazyListState = rememberLazyListState()
  val focusManager = LocalFocusManager.current
  val focusRequester = remember { FocusRequester() }
  val keyboardController = LocalSoftwareKeyboardController.current
  val pauseSearchHistory by rememberPreference(PauseSearchHistoryKey, defaultValue = false)

  var isSearchFocused by remember { mutableStateOf(false) }

  val encodedQuery = navController.currentBackStackEntry?.arguments?.getString("query") ?: ""
  val decodedQuery =
    remember(encodedQuery) {
      try {
        URLDecoder.decode(encodedQuery, "UTF-8")
      } catch (e: Exception) {
        encodedQuery
      }
    }

  var query by
    rememberSaveable(stateSaver = TextFieldValue.Saver) {
      mutableStateOf(TextFieldValue(decodedQuery, TextRange(decodedQuery.length)))
    }

  BackHandler(enabled = isSearchFocused) {
    isSearchFocused = false
    query = TextFieldValue(decodedQuery, TextRange(decodedQuery.length))
    focusManager.clearFocus(force = true)
    keyboardController?.hide()
  }

  val onSearch: (String) -> Unit = remember(decodedQuery) {
    { searchQuery ->
      if (searchQuery.isNotEmpty()) {
        isSearchFocused = false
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

  // Auto-dismiss keyboard when results land
  LaunchedEffect(decodedQuery) {
    isSearchFocused = false
    query = TextFieldValue(decodedQuery, TextRange(decodedQuery.length))
    focusManager.clearFocus(force = true)
    keyboardController?.hide()
    delay(200)
    keyboardController?.hide()
  }

  // Dismiss keyboard when list is dragged
  val isListDragging by lazyListState.interactionSource.collectIsDraggedAsState()
  LaunchedEffect(isListDragging) {
    if (isListDragging) {
      focusManager.clearFocus(force = true)
      keyboardController?.hide()
    }
  }

  val searchFilter by viewModel.filter.collectAsState()
  val searchSummary = viewModel.summaryPage
  val itemsPage by
    remember(searchFilter) {
      derivedStateOf { searchFilter?.value?.let { viewModel.viewStateMap[it] } }
    }

  LaunchedEffect(lazyListState) {
    snapshotFlow { lazyListState.layoutInfo.visibleItemsInfo.any { it.key == "loading" } }
      .collect { shouldLoadMore ->
        if (!shouldLoadMore) return@collect
        viewModel.loadMore()
      }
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

  Column(
    modifier =
      Modifier.fillMaxSize()
        .background(if (pureBlack) Color.Black else palette.background)
        .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
  ) {
    // 1. Sonance Architectural Search Capsule
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 6.dp)
          .height(52.dp)
          .clip(SonanceShapes.Pill)
          .background(palette.elevated)
          .border(
            1.dp,
            if (isSearchFocused) palette.accent else palette.border,
            SonanceShapes.Pill
          )
          .reactiveTouchLoop(accentColor = palette.accent)
          .clickable {
            isSearchFocused = true
            focusRequester.requestFocus()
            keyboardController?.show()
          }
          .padding(horizontal = 10.dp),
      contentAlignment = Alignment.CenterStart,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        IconButton(
          onClick = {
            if (isSearchFocused) {
              isSearchFocused = false
              query = TextFieldValue(decodedQuery, TextRange(decodedQuery.length))
              focusManager.clearFocus(force = true)
              keyboardController?.hide()
            } else {
              navController.navigateUp()
            }
          },
          modifier = Modifier.size(34.dp),
        ) {
          Icon(
            painter = painterResource(R.drawable.arrow_back),
            contentDescription = stringResource(R.string.dismiss),
            tint = palette.accent,
            modifier = Modifier.size(20.dp),
          )
        }

        Spacer(modifier = Modifier.width(6.dp))

        Box(
          modifier = Modifier.weight(1f),
          contentAlignment = Alignment.CenterStart,
        ) {
          if (query.text.isEmpty()) {
            Text(
              text = "Cari lagu, artis, atau album...",
              style =
                TextStyle(
                  color = palette.textLow,
                  fontSize = 15.sp,
                  fontWeight = FontWeight.Medium,
                ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          BasicTextField(
            value = query,
            onValueChange = { query = it },
            modifier =
              Modifier.fillMaxWidth()
                .focusRequester(focusRequester)
                .onFocusChanged { focusState ->
                  if (focusState.isFocused) {
                    isSearchFocused = true
                  }
                },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions =
              KeyboardActions(
                onSearch = {
                  focusManager.clearFocus(force = true)
                  keyboardController?.hide()
                  isSearchFocused = false
                  onSearch(query.text)
                }
              ),
            textStyle =
              TextStyle(
                color = palette.textHigh,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
              ),
            cursorBrush = SolidColor(palette.accent),
          )
        }

        if (query.text.isNotEmpty()) {
          IconButton(
            onClick = {
              query = TextFieldValue("")
              isSearchFocused = true
              focusRequester.requestFocus()
              keyboardController?.show()
            },
            modifier = Modifier.size(32.dp),
          ) {
            Icon(
              painter = painterResource(R.drawable.close),
              contentDescription = "Clear",
              tint = palette.textMedium,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }

    // 2. Clean 5-Item Filter Chips Row
    LazyRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
    ) {
      items(filterChips) { (filterItem, label) ->
        val isSelected = searchFilter == filterItem
        Box(
          modifier =
            Modifier.height(34.dp)
              .clip(SonanceShapes.Pill)
              .background(if (isSelected) palette.accent else palette.card)
              .border(
                1.dp,
                if (isSelected) Color.Transparent else palette.border,
                SonanceShapes.Pill
              )
              .reactiveTouchLoop(accentColor = palette.accent)
              .clickable {
                if (searchFilter != filterItem) {
                  viewModel.filter.value = filterItem
                  coroutineScope.launch { lazyListState.scrollToItem(0) }
                }
              }
              .padding(horizontal = 14.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = label,
            style =
              MaterialTheme.typography.labelMedium.copy(
                fontSize = 13.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
              ),
            color = if (isSelected) Color.Black else palette.textMedium,
          )
        }
      }
    }

    // 3. Search Results Content
    Box(modifier = Modifier.weight(1f)) {
      LazyColumn(
        state = lazyListState,
        modifier = Modifier.fillMaxSize(),
        contentPadding =
          PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 10.dp,
            bottom = MiniPlayerHeight + MiniPlayerBottomSpacing + NavigationBarHeight + 28.dp,
          ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // --- CASE 1: Tab "Semua" (Summary View) ---
        if (searchFilter == null) {
          if (searchSummary == null) {
            // Skeleton shimmer while loading
            item(key = "skeleton_top") {
              SonanceSearchSkeleton()
            }
          } else {
            val summaries = searchSummary.summaries

            // A. Top Result Hero Card
            val topResultSummary =
              summaries.firstOrNull {
                it.title.equals("Top result", ignoreCase = true) ||
                  it.title.equals("Hasil teratas", ignoreCase = true)
              }
            val topItem = topResultSummary?.items?.firstOrNull()
              ?: summaries.firstOrNull()?.items?.firstOrNull()

            if (topItem != null) {
              item(key = "section_top_result") {
                SonanceTopResultCard(
                  item = topItem,
                  isActive =
                    when (topItem) {
                      is SongItem -> mediaMetadata?.id == topItem.id
                      is AlbumItem -> mediaMetadata?.album?.id == topItem.id
                      else -> false
                    },
                  isPlaying = isPlaying,
                  onPlayClick = {
                    when (topItem) {
                      is SongItem -> {
                        if (topItem.id == mediaMetadata?.id) {
                          playerConnection.togglePlayPause()
                        } else {
                          playerConnection.playQueue(YouTubeQueue.radio(topItem.toMediaMetadata()))
                        }
                      }
                      is ArtistItem -> {
                        topItem.radioEndpoint?.let {
                          playerConnection.playQueue(
                            YouTubeQueue(WatchEndpoint(playlistId = it.playlistId))
                          )
                        } ?: navController.navigate("artist/${topItem.id}")
                      }
                      is AlbumItem -> navController.navigate("album/${topItem.id}")
                      is PlaylistItem -> navController.navigate("online_playlist/${topItem.id}")
                    }
                  },
                  onCardClick = {
                    when (topItem) {
                      is SongItem -> {
                        if (topItem.id == mediaMetadata?.id) {
                          playerConnection.togglePlayPause()
                        } else {
                          playerConnection.playQueue(YouTubeQueue.radio(topItem.toMediaMetadata()))
                        }
                      }
                      is ArtistItem -> navController.navigate("artist/${topItem.id}")
                      is AlbumItem -> navController.navigate("album/${topItem.id}")
                      is PlaylistItem -> navController.navigate("online_playlist/${topItem.id}")
                    }
                  },
                )
              }
            }

            // B. Popular Songs Section
            val songSummary =
              summaries.firstOrNull {
                it.title.equals("Songs", ignoreCase = true) ||
                  it.title.equals("Lagu", ignoreCase = true)
              }
            val candidateSongs =
              songSummary?.items?.filterIsInstance<SongItem>()
                ?: summaries.flatMap { it.items }.filterIsInstance<SongItem>()
            val popularSongs =
              candidateSongs
                .filter { it.id != (topItem as? SongItem)?.id }
                .distinctBy { it.id }
                .take(4)

            if (popularSongs.isNotEmpty()) {
              item(key = "header_popular_songs") {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "Lagu Populer",
                    style =
                      MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                      ),
                    color = palette.textHigh,
                  )
                  Text(
                    text = "Lihat Semua",
                    style =
                      MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                      ),
                    color = palette.accent,
                    modifier =
                      Modifier.clip(SonanceShapes.Tag)
                        .clickable { viewModel.filter.value = FILTER_SONG }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                  )
                }
              }

              itemsIndexed(
                items = popularSongs,
                key = { _, song -> "popular_${song.id}" },
              ) { index, song ->
                SonanceSearchResultSongItem(
                  song = song,
                  index = index + 1,
                  isActive = mediaMetadata?.id == song.id,
                  isPlaying = isPlaying,
                  onClick = {
                    if (song.id == mediaMetadata?.id) {
                      playerConnection.togglePlayPause()
                    } else {
                      playerConnection.playQueue(
                        ListQueue(
                          title = query.text,
                          items = popularSongs.map { it.toMediaItem() },
                          startIndex = index,
                          preloadItem = song.toMediaMetadata(),
                        )
                      )
                    }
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

            // C. Albums & Singles Section
            val albumSummary =
              summaries.firstOrNull {
                it.title.equals("Albums", ignoreCase = true) ||
                  it.title.equals("Album", ignoreCase = true)
              }
            val candidateAlbums =
              albumSummary?.items?.filterIsInstance<AlbumItem>()
                ?: summaries.flatMap { it.items }.filterIsInstance<AlbumItem>()
            val albums = candidateAlbums.distinctBy { it.id }.take(8)

            if (albums.isNotEmpty()) {
              item(key = "header_albums") {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "Album & Single",
                    style =
                      MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                      ),
                    color = palette.textHigh,
                  )
                  Text(
                    text = "Lihat Semua",
                    style =
                      MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                      ),
                    color = palette.accent,
                    modifier =
                      Modifier.clip(SonanceShapes.Tag)
                        .clickable { viewModel.filter.value = FILTER_ALBUM }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                  )
                }
              }

              item(key = "row_albums") {
                LazyRow(
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                  contentPadding = PaddingValues(horizontal = 2.dp),
                ) {
                  items(albums, key = { it.id }) { album ->
                    SonanceSearchResultAlbumCard(
                      album = album,
                      onClick = { navController.navigate("album/${album.id}") },
                    )
                  }
                }
              }
            }

            // D. Related Artists Section
            val artistSummary =
              summaries.firstOrNull {
                it.title.equals("Artists", ignoreCase = true) ||
                  it.title.equals("Artis", ignoreCase = true)
              }
            val candidateArtists =
              artistSummary?.items?.filterIsInstance<ArtistItem>()
                ?: summaries.flatMap { it.items }.filterIsInstance<ArtistItem>()
            val artists =
              candidateArtists
                .filter { it.id != (topItem as? ArtistItem)?.id }
                .distinctBy { it.id }
                .take(8)

            if (artists.isNotEmpty()) {
              item(key = "header_artists") {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "Artis Terkait",
                    style =
                      MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                      ),
                    color = palette.textHigh,
                  )
                  Text(
                    text = "Lihat Semua",
                    style =
                      MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                      ),
                    color = palette.accent,
                    modifier =
                      Modifier.clip(SonanceShapes.Tag)
                        .clickable { viewModel.filter.value = FILTER_ARTIST }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                  )
                }
              }

              item(key = "row_artists") {
                LazyRow(
                  horizontalArrangement = Arrangement.spacedBy(14.dp),
                  contentPadding = PaddingValues(horizontal = 2.dp),
                ) {
                  items(artists, key = { it.id }) { artist ->
                    SonanceSearchResultArtistCard(
                      artist = artist,
                      onClick = { navController.navigate("artist/${artist.id}") },
                    )
                  }
                }
              }
            }

            // E. Playlists Section
            val playlistSummary =
              summaries.firstOrNull { it.title.contains("playlist", ignoreCase = true) }
            val candidatePlaylists =
              playlistSummary?.items?.filterIsInstance<PlaylistItem>()
                ?: summaries.flatMap { it.items }.filterIsInstance<PlaylistItem>()
            val playlists = candidatePlaylists.distinctBy { it.id }.take(8)

            if (playlists.isNotEmpty()) {
              item(key = "header_playlists") {
                Text(
                  text = "Daftar Putar Terkait",
                  style =
                    MaterialTheme.typography.titleSmall.copy(
                      fontWeight = FontWeight.Bold,
                      fontSize = 15.sp,
                    ),
                  color = palette.textHigh,
                  modifier = Modifier.padding(horizontal = 2.dp),
                )
              }

              item(key = "row_playlists") {
                LazyRow(
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                  contentPadding = PaddingValues(horizontal = 2.dp),
                ) {
                  items(playlists, key = { it.id }) { playlist ->
                    SonanceSearchResultPlaylistCard(
                      playlist = playlist,
                      onClick = { navController.navigate("online_playlist/${playlist.id}") },
                    )
                  }
                }
              }
            }

            if (summaries.isEmpty()) {
              item {
                EmptyPlaceholder(
                  icon = R.drawable.search,
                  text = stringResource(R.string.no_results_found),
                )
              }
            }
          }
        } else {
          // --- CASE 2: Tab Spesifik (Filtered Paginated List) ---
          if (itemsPage == null) {
            item {
              ShimmerHost { repeat(7) { ListItemPlaceHolder() } }
            }
          } else {
            val filteredItems = itemsPage?.items.orEmpty().distinctBy { it.id }

            if (filteredItems.isEmpty()) {
              item {
                EmptyPlaceholder(
                  icon = R.drawable.search,
                  text = stringResource(R.string.no_results_found),
                )
              }
            } else {
              itemsIndexed(
                items = filteredItems,
                key = { index, item -> "filtered_${item.id}_$index" },
              ) { index, item ->
                when (item) {
                  is SongItem -> {
                    SonanceSearchResultSongItem(
                      song = item,
                      index = index + 1,
                      isActive = mediaMetadata?.id == item.id,
                      isPlaying = isPlaying,
                      onClick = {
                        if (item.id == mediaMetadata?.id) {
                          playerConnection.togglePlayPause()
                        } else {
                          val allSongs =
                            itemsPage?.items?.filterIsInstance<SongItem>().orEmpty()
                          if (allSongs.size > 1) {
                            val startIndex =
                              allSongs.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                            playerConnection.playQueue(
                              ListQueue(
                                title = query.text,
                                items = allSongs.map { it.toMediaItem() },
                                startIndex = startIndex,
                                preloadItem = item.toMediaMetadata(),
                              )
                            )
                          } else {
                            playerConnection.playQueue(YouTubeQueue.radio(item.toMediaMetadata()))
                          }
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
                  }
                  is ArtistItem -> {
                    SonanceSearchResultArtistRow(
                      artist = item,
                      onClick = { navController.navigate("artist/${item.id}") },
                      onMoreClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        menuState.show {
                          YouTubeArtistMenu(
                            artist = item,
                            onDismiss = menuState::dismiss,
                          )
                        }
                      },
                    )
                  }
                  is AlbumItem -> {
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
                  }
                  is PlaylistItem -> {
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
              }

              if (itemsPage?.continuation != null) {
                item(key = "loading") {
                  ShimmerHost { repeat(3) { ListItemPlaceHolder() } }
                }
              }
            }
          }
        }
      }

      // 4. Search Suggestions Overlay
      if (isSearchFocused) {
        OnlineSearchScreen(
          query = query.text,
          onQueryChange = { query = it },
          navController = navController,
          onSearch = onSearch,
          onDismiss = {
            isSearchFocused = false
            query = TextFieldValue(decodedQuery, TextRange(decodedQuery.length))
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
          },
          pureBlack = pureBlack,
        )
      }
    }
  }
}

/**
 * Top Result Hero Card (Artist, Song, Album, or Playlist)
 */
@Composable
fun SonanceTopResultCard(
  item: YTItem,
  isActive: Boolean,
  isPlaying: Boolean,
  onPlayClick: () -> Unit,
  onCardClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalSonancePalette.current

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = "Hasil Teratas",
      style =
        MaterialTheme.typography.titleSmall.copy(
          fontWeight = FontWeight.Bold,
          fontSize = 15.sp,
        ),
      color = palette.textHigh,
      modifier = Modifier.padding(horizontal = 2.dp),
    )

    Box(
      modifier =
        Modifier.fillMaxWidth()
          .clip(SonanceShapes.Card)
          .background(palette.card)
          .border(1.dp, palette.border, SonanceShapes.Card)
          .reactiveTouchLoop(accentColor = palette.accent)
          .clickable(onClick = onCardClick)
          .padding(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        when (item) {
          is ArtistItem -> {
            AsyncImage(
              model = item.thumbnail,
              contentDescription = item.title,
              contentScale = ContentScale.Crop,
              modifier =
                Modifier.size(72.dp)
                  .clip(CircleShape)
                  .border(1.dp, palette.border, CircleShape),
            )

            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Box(
                modifier =
                  Modifier.clip(SonanceShapes.Pill)
                    .background(palette.accent.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
              ) {
                Text(
                  text = "Artis",
                  style =
                    MaterialTheme.typography.labelSmall.copy(
                      fontWeight = FontWeight.Bold,
                      fontSize = 11.sp,
                    ),
                  color = palette.accent,
                )
              }
              Text(
                text = item.title,
                style =
                  MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                  ),
                color = palette.textHigh,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "Buka profil artis",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = palette.textMedium,
              )
            }

            Box(
              modifier =
                Modifier.size(42.dp)
                  .clip(CircleShape)
                  .background(palette.accent.copy(alpha = 0.15f))
                  .clickable(onClick = onPlayClick),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                painter = painterResource(R.drawable.arrow_forward),
                contentDescription = "Buka",
                tint = palette.accent,
                modifier = Modifier.size(18.dp),
              )
            }
          }
          is SongItem -> {
            Box(modifier = Modifier.size(72.dp)) {
              AsyncImage(
                model = item.thumbnail,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)),
              )
              if (isActive && isPlaying) {
                Box(
                  modifier =
                    Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)),
                  contentAlignment = Alignment.Center,
                ) {
                  PlayingIndicator(
                    color = palette.accent,
                    modifier = Modifier.size(20.dp),
                    bars = 3,
                    barWidth = 3.dp,
                  )
                }
              }
            }

            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Box(
                modifier =
                  Modifier.clip(SonanceShapes.Pill)
                    .background(palette.accent.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
              ) {
                Text(
                  text = "Lagu",
                  style =
                    MaterialTheme.typography.labelSmall.copy(
                      fontWeight = FontWeight.Bold,
                      fontSize = 11.sp,
                    ),
                  color = palette.accent,
                )
              }
              Text(
                text = item.title,
                style =
                  MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                  ),
                color = if (isActive) palette.accent else palette.textHigh,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = item.artists.joinToString { it.name },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = palette.textMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            Box(
              modifier =
                Modifier.size(42.dp)
                  .clip(CircleShape)
                  .background(palette.accent)
                  .clickable(onClick = onPlayClick),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                painter =
                  painterResource(
                    if (isActive && isPlaying) R.drawable.pause else R.drawable.play
                  ),
                contentDescription = "Putar",
                tint = Color.Black,
                modifier = Modifier.size(18.dp),
              )
            }
          }
          is AlbumItem -> {
            AsyncImage(
              model = item.thumbnail,
              contentDescription = item.title,
              contentScale = ContentScale.Crop,
              modifier =
                Modifier.size(72.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .border(1.dp, palette.border, RoundedCornerShape(10.dp)),
            )

            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Box(
                modifier =
                  Modifier.clip(SonanceShapes.Pill)
                    .background(palette.accent.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
              ) {
                Text(
                  text = "Album",
                  style =
                    MaterialTheme.typography.labelSmall.copy(
                      fontWeight = FontWeight.Bold,
                      fontSize = 11.sp,
                    ),
                  color = palette.accent,
                )
              }
              Text(
                text = item.title,
                style =
                  MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                  ),
                color = palette.textHigh,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text =
                  item.artists?.joinToString { it.name }
                    ?: item.year?.toString()
                    ?: "Buka album",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = palette.textMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            Box(
              modifier =
                Modifier.size(42.dp)
                  .clip(CircleShape)
                  .background(palette.accent.copy(alpha = 0.15f))
                  .clickable(onClick = onPlayClick),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                painter = painterResource(R.drawable.arrow_forward),
                contentDescription = "Buka",
                tint = palette.accent,
                modifier = Modifier.size(18.dp),
              )
            }
          }
          is PlaylistItem -> {
            AsyncImage(
              model = item.thumbnail,
              contentDescription = item.title,
              contentScale = ContentScale.Crop,
              modifier =
                Modifier.size(72.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .border(1.dp, palette.border, RoundedCornerShape(10.dp)),
            )

            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Box(
                modifier =
                  Modifier.clip(SonanceShapes.Pill)
                    .background(palette.accent.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
              ) {
                Text(
                  text = "Daftar Putar",
                  style =
                    MaterialTheme.typography.labelSmall.copy(
                      fontWeight = FontWeight.Bold,
                      fontSize = 11.sp,
                    ),
                  color = palette.accent,
                )
              }
              Text(
                text = item.title,
                style =
                  MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                  ),
                color = palette.textHigh,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = item.author?.name ?: "Daftar Putar Pilihan",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = palette.textMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            Box(
              modifier =
                Modifier.size(42.dp)
                  .clip(CircleShape)
                  .background(palette.accent.copy(alpha = 0.15f))
                  .clickable(onClick = onPlayClick),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                painter = painterResource(R.drawable.arrow_forward),
                contentDescription = "Buka",
                tint = palette.accent,
                modifier = Modifier.size(18.dp),
              )
            }
          }
          else -> {}
        }
      }
    }
  }
}

/**
 * Ergonomic Song Row Item
 */
@Composable
fun SonanceSearchResultSongItem(
  song: SongItem,
  index: Int,
  isActive: Boolean,
  isPlaying: Boolean,
  onClick: () -> Unit,
  onMoreClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalSonancePalette.current

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .height(60.dp)
        .clip(RoundedCornerShape(10.dp))
        .reactiveTouchLoop(accentColor = palette.accent)
        .clickable(onClick = onClick)
        .padding(horizontal = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    // Thumbnail with Playing Indicator Overlay
    Box(
      modifier = Modifier.size(46.dp).clip(RoundedCornerShape(8.dp)),
      contentAlignment = Alignment.Center,
    ) {
      AsyncImage(
        model = song.thumbnail,
        contentDescription = song.title,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      if (isActive && isPlaying) {
        Box(
          modifier =
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)),
          contentAlignment = Alignment.Center,
        ) {
          PlayingIndicator(
            color = palette.accent,
            modifier = Modifier.size(16.dp),
            bars = 3,
            barWidth = 2.dp,
          )
        }
      }
    }

    Spacer(modifier = Modifier.width(12.dp))

    // Title and Artist
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.Center,
    ) {
      Text(
        text = song.title,
        style =
          MaterialTheme.typography.bodyMedium.copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
          ),
        color = if (isActive) palette.accent else palette.textHigh,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text =
          buildString {
            append(song.artists.joinToString { it.name })
            val duration = song.duration
            if (duration != null && duration > 0) {
              val minutes = duration / 60
              val seconds = duration % 60
              append(" • %d:%02d".format(minutes, seconds))
            }
          },
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
        color = palette.textMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    // Comfortable 42dp thumb-friendly More button
    IconButton(
      onClick = onMoreClick,
      modifier = Modifier.size(42.dp),
    ) {
      Icon(
        painter = painterResource(R.drawable.more_vert),
        contentDescription = "Opsi",
        tint = palette.textMedium,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

/**
 * Album Card for Horizontal Carousel
 */
@Composable
fun SonanceSearchResultAlbumCard(
  album: AlbumItem,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalSonancePalette.current

  Column(
    modifier =
      modifier
        .width(120.dp)
        .clip(SonanceShapes.Card)
        .reactiveTouchLoop(accentColor = palette.accent)
        .clickable(onClick = onClick),
  ) {
    AsyncImage(
      model = album.thumbnail,
      contentDescription = album.title,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.size(120.dp)
          .clip(RoundedCornerShape(10.dp))
          .border(1.dp, palette.border, RoundedCornerShape(10.dp)),
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = album.title,
      style =
        MaterialTheme.typography.labelMedium.copy(
          fontWeight = FontWeight.Bold,
          fontSize = 13.sp,
        ),
      color = palette.textHigh,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = album.artists?.joinToString { it.name } ?: album.year?.toString() ?: "Album",
      style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
      color = palette.textMedium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

/**
 * Artist Card for Horizontal Carousel
 */
@Composable
fun SonanceSearchResultArtistCard(
  artist: ArtistItem,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalSonancePalette.current

  Column(
    modifier =
      modifier
        .width(88.dp)
        .reactiveTouchLoop(accentColor = palette.accent)
        .clickable(onClick = onClick),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    AsyncImage(
      model = artist.thumbnail,
      contentDescription = artist.title,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.size(76.dp)
          .clip(CircleShape)
          .border(1.dp, palette.border, CircleShape),
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = artist.title,
      style =
        MaterialTheme.typography.labelMedium.copy(
          fontWeight = FontWeight.SemiBold,
          fontSize = 12.sp,
        ),
      color = palette.textHigh,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = "Artis",
      style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
      color = palette.textMedium,
    )
  }
}

/**
 * Playlist Card for Horizontal Carousel
 */
@Composable
fun SonanceSearchResultPlaylistCard(
  playlist: PlaylistItem,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalSonancePalette.current

  Column(
    modifier =
      modifier
        .width(120.dp)
        .clip(SonanceShapes.Card)
        .reactiveTouchLoop(accentColor = palette.accent)
        .clickable(onClick = onClick),
  ) {
    AsyncImage(
      model = playlist.thumbnail,
      contentDescription = playlist.title,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.size(120.dp)
          .clip(RoundedCornerShape(10.dp))
          .border(1.dp, palette.border, RoundedCornerShape(10.dp)),
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = playlist.title,
      style =
        MaterialTheme.typography.labelMedium.copy(
          fontWeight = FontWeight.Bold,
          fontSize = 13.sp,
        ),
      color = palette.textHigh,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = playlist.author?.name ?: "Daftar Putar",
      style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
      color = palette.textMedium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

/**
 * Filtered Artist Row
 */
@Composable
fun SonanceSearchResultArtistRow(
  artist: ArtistItem,
  onClick: () -> Unit,
  onMoreClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalSonancePalette.current

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .height(64.dp)
        .clip(RoundedCornerShape(10.dp))
        .reactiveTouchLoop(accentColor = palette.accent)
        .clickable(onClick = onClick)
        .padding(horizontal = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    AsyncImage(
      model = artist.thumbnail,
      contentDescription = artist.title,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.size(48.dp)
          .clip(CircleShape)
          .border(1.dp, palette.border, CircleShape),
    )

    Spacer(modifier = Modifier.width(12.dp))

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.Center,
    ) {
      Text(
        text = artist.title,
        style =
          MaterialTheme.typography.bodyMedium.copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
          ),
        color = palette.textHigh,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = "Artis",
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
        color = palette.textMedium,
      )
    }

    IconButton(
      onClick = onMoreClick,
      modifier = Modifier.size(42.dp),
    ) {
      Icon(
        painter = painterResource(R.drawable.more_vert),
        contentDescription = "Opsi",
        tint = palette.textMedium,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

/**
 * Filtered Album Row
 */
@Composable
fun SonanceSearchResultAlbumRow(
  album: AlbumItem,
  onClick: () -> Unit,
  onMoreClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalSonancePalette.current

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .height(64.dp)
        .clip(RoundedCornerShape(10.dp))
        .reactiveTouchLoop(accentColor = palette.accent)
        .clickable(onClick = onClick)
        .padding(horizontal = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    AsyncImage(
      model = album.thumbnail,
      contentDescription = album.title,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.size(48.dp)
          .clip(RoundedCornerShape(8.dp))
          .border(1.dp, palette.border, RoundedCornerShape(8.dp)),
    )

    Spacer(modifier = Modifier.width(12.dp))

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.Center,
    ) {
      Text(
        text = album.title,
        style =
          MaterialTheme.typography.bodyMedium.copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
          ),
        color = palette.textHigh,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = album.artists?.joinToString { it.name } ?: album.year?.toString() ?: "Album",
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
        color = palette.textMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    IconButton(
      onClick = onMoreClick,
      modifier = Modifier.size(42.dp),
    ) {
      Icon(
        painter = painterResource(R.drawable.more_vert),
        contentDescription = "Opsi",
        tint = palette.textMedium,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

/**
 * Filtered Playlist Row
 */
@Composable
fun SonanceSearchResultPlaylistRow(
  playlist: PlaylistItem,
  onClick: () -> Unit,
  onMoreClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalSonancePalette.current

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .height(64.dp)
        .clip(RoundedCornerShape(10.dp))
        .reactiveTouchLoop(accentColor = palette.accent)
        .clickable(onClick = onClick)
        .padding(horizontal = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    AsyncImage(
      model = playlist.thumbnail,
      contentDescription = playlist.title,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.size(48.dp)
          .clip(RoundedCornerShape(8.dp))
          .border(1.dp, palette.border, RoundedCornerShape(8.dp)),
    )

    Spacer(modifier = Modifier.width(12.dp))

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.Center,
    ) {
      Text(
        text = playlist.title,
        style =
          MaterialTheme.typography.bodyMedium.copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
          ),
        color = palette.textHigh,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = playlist.author?.name ?: "Daftar Putar",
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
        color = palette.textMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    IconButton(
      onClick = onMoreClick,
      modifier = Modifier.size(42.dp),
    ) {
      Icon(
        painter = painterResource(R.drawable.more_vert),
        contentDescription = "Opsi",
        tint = palette.textMedium,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

/**
 * Precision Search Skeleton Shimmer
 */
@Composable
fun SonanceSearchSkeleton(modifier: Modifier = Modifier) {
  val palette = LocalSonancePalette.current

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Top Result Skeleton Card
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(100.dp)
          .clip(SonanceShapes.Card)
          .background(palette.card.copy(alpha = 0.5f))
          .border(1.dp, palette.border, SonanceShapes.Card)
    )

    // 4 Song Row Skeletons
    repeat(4) {
      Row(
        modifier = Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier =
            Modifier.size(46.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(palette.card.copy(alpha = 0.5f))
        )
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Box(
            modifier =
              Modifier.fillMaxWidth(0.65f)
                .height(14.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(palette.card.copy(alpha = 0.5f))
          )
          Box(
            modifier =
              Modifier.fillMaxWidth(0.35f)
                .height(10.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(palette.card.copy(alpha = 0.35f))
          )
        }
      }
    }
  }
}
