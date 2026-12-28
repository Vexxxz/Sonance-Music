package vex.sonance.app.ui.screens.search

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.db.entities.SearchHistory
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.playback.queues.ListQueue
import vex.sonance.app.playback.queues.YouTubeQueue
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.MenuState
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.StageSurfaceRow
import vex.sonance.app.ui.component.StageUndoBar
import vex.sonance.app.ui.component.YouTubeListItem
import vex.sonance.app.ui.menu.YouTubeAlbumMenu
import vex.sonance.app.ui.menu.YouTubeArtistMenu
import vex.sonance.app.ui.menu.YouTubePlaylistMenu
import vex.sonance.app.ui.menu.YouTubeSongMenu
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.getGroupedShape
import vex.sonance.app.utils.listItemShape
import vex.sonance.app.viewmodels.OnlineSearchSuggestionViewModel
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.utils.YouTubeUrlParser

@OptIn(
  ExperimentalFoundationApi::class,
  ExperimentalComposeUiApi::class,
  ExperimentalMaterial3Api::class,
  FlowPreview::class,
)
@Composable
fun OnlineSearchScreen(
  query: String,
  onQueryChange: (TextFieldValue) -> Unit,
  navController: NavController,
  onSearch: (String) -> Unit,
  onDismiss: () -> Unit,
  pureBlack: Boolean,
  viewModel: OnlineSearchSuggestionViewModel = hiltViewModel(),
) {
  val colors = SonanceStageTokens.colors
  val database = LocalDatabase.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val menuState = LocalMenuState.current
  val playerConnection = LocalPlayerConnection.current ?: return

  val haptic = LocalHapticFeedback.current
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
  val coroutineScope = rememberCoroutineScope()
  val viewState by viewModel.viewState.collectAsState()
  val lazyListState = rememberLazyListState()
  var deletedEntry by remember { mutableStateOf<SearchHistory?>(null) }

  LaunchedEffect(Unit) {
    snapshotFlow { lazyListState.firstVisibleItemScrollOffset }
      .drop(1)
      .collect { keyboardController?.hide() }
  }

  LaunchedEffect(query) {
    if (!YouTubeUrlParser.isYouTubeUrl(query)) {
      delay(300L)
    }
    viewModel.query.value = query
  }

  val listBackground = if (pureBlack) Color.Black else colors.canvas

  Box(modifier = Modifier.fillMaxSize().background(listBackground)) {
    LazyColumn(
      state = lazyListState,
      contentPadding =
        PaddingValues(
          start = 16.dp,
          end = 16.dp,
          top = 12.dp,
          bottom =
            LocalPlayerAwareWindowInsets.current
              .only(WindowInsetsSides.Bottom)
              .asPaddingValues()
              .calculateBottomPadding() + 16.dp,
        ),
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
      suggestionHistorySection(
        history = viewState.history,
        pureBlack = pureBlack,
        onQueryChange = onQueryChange,
        onSearch = onSearch,
        onDismiss = onDismiss,
        onDeleteHistory = { item ->
          deletedEntry = item
          coroutineScope.launch(Dispatchers.IO) { database.query { delete(item) } }
        },
      )

      if (query.isBlank()) {
        item(key = "online_quick_search_ideas", contentType = "ideas_strip") {
          DiscoverySearchIdeasSection(
            ideas = QUICK_SEARCH_IDEAS,
            onIdeaClick = { idea ->
              onSearch(idea)
              onDismiss()
            },
            modifier = Modifier.padding(top = 6.dp),
          )
        }
      }

      if (viewState.history.isNotEmpty() && viewState.suggestions.isNotEmpty()) {
        item(key = "history_suggestion_spacer") {
          Spacer(modifier = Modifier.height(6.dp).animateItem())
        }
      }

      suggestionQuerySection(
        suggestions = viewState.suggestions,
        pureBlack = pureBlack,
        onQueryChange = onQueryChange,
        onSearch = onSearch,
        onDismiss = onDismiss,
      )

      suggestionItemsSection(
        items = viewState.items,
        isFromLink = viewState.isFromLink,
        query = query,
        mediaMetadata = mediaMetadata,
        isPlaying = isPlaying,
        itemBackground = if (pureBlack) Color.Black else colors.sleeve,
        onItemClick = { item ->
          handleSuggestedItemClick(
            item = item,
            allItems = viewState.items,
            query = query,
            mediaMetadata = mediaMetadata,
            playerConnection = playerConnection,
            navController = navController,
            onDismiss = onDismiss,
          )
        },
        onItemLongClick = { item ->
          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
          showSuggestionItemMenu(menuState, navController, coroutineScope, item, onDismiss)
        },
        onMoreClick = { item ->
          showSuggestionItemMenu(menuState, navController, coroutineScope, item, onDismiss)
        },
      )
    }

    StageUndoBar(
      visible = deletedEntry != null,
      message = "Riwayat '${deletedEntry?.query.orEmpty()}' dihapus",
      onUndo = {
        val snapshot = deletedEntry
        deletedEntry = null
        if (snapshot != null) {
          coroutineScope.launch(Dispatchers.IO) {
            database.query { insert(SearchHistory(query = snapshot.query)) }
          }
        }
      },
      onDismiss = { deletedEntry = null },
      modifier =
        Modifier
          .align(Alignment.BottomCenter)
          .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
          .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Bottom)),
    )
  }
}

private fun LazyListScope.suggestionHistorySection(
  history: List<SearchHistory>,
  pureBlack: Boolean,
  onQueryChange: (TextFieldValue) -> Unit,
  onSearch: (String) -> Unit,
  onDismiss: () -> Unit,
  onDeleteHistory: (SearchHistory) -> Unit,
) {
  if (history.isEmpty()) return

  suggestionSectionHeader(
    key = "history_header",
    titleRes = R.string.search_history,
    topPadding = 4.dp,
    bottomPadding = 2.dp,
  )
  itemsIndexed(
    items = history,
    key = { _, it -> "history_${it.query}" },
    contentType = { _, _ -> "history_row" },
  ) { index, entry ->
    SuggestionItem(
      query = entry.query,
      online = false,
      shape = getGroupedShape(index, history.size),
      onClick = {
        onSearch(entry.query)
        onDismiss()
      },
      onDelete = { onDeleteHistory(entry) },
      onFillTextField = {
        onQueryChange(TextFieldValue(entry.query, TextRange(entry.query.length)))
      },
      modifier = Modifier.animateItem(),
      pureBlack = pureBlack,
    )
  }
}

private fun LazyListScope.suggestionQuerySection(
  suggestions: List<String>,
  pureBlack: Boolean,
  onQueryChange: (TextFieldValue) -> Unit,
  onSearch: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  if (suggestions.isEmpty()) return

  suggestionSectionHeader(
    key = "suggestions_header",
    titleRes = R.string.suggestions,
    topPadding = 4.dp,
    bottomPadding = 2.dp,
  )
  itemsIndexed(
    items = suggestions,
    key = { _, it -> "suggestion_$it" },
    contentType = { _, _ -> "suggestion_row" },
  ) { index, suggestion ->
    SuggestionItem(
      query = suggestion,
      online = true,
      shape = getGroupedShape(index, suggestions.size),
      onClick = {
        onSearch(suggestion)
        onDismiss()
      },
      onFillTextField = {
        onQueryChange(TextFieldValue(suggestion, TextRange(suggestion.length)))
      },
      modifier = Modifier.animateItem(),
      pureBlack = pureBlack,
    )
  }
}

private fun LazyListScope.suggestionItemsSection(
  items: List<YTItem>,
  isFromLink: Boolean,
  query: String,
  mediaMetadata: MediaMetadata?,
  isPlaying: Boolean,
  itemBackground: Color,
  onItemClick: (YTItem) -> Unit,
  onItemLongClick: (YTItem) -> Unit,
  onMoreClick: (YTItem) -> Unit,
) {
  if (items.isEmpty()) return

  suggestionSectionHeader(
    key = "search_divider",
    titleRes = if (isFromLink) R.string.parsed_from_link else R.string.top_result,
    topPadding = 6.dp,
    bottomPadding = 2.dp,
  )
  itemsIndexed(
    items = items,
    key = { _, it -> "item_${it.id}" },
    contentType = { _, _ -> "suggested_media" },
  ) { index, item ->
    SuggestedResultRow(
      item = item,
      shape = listItemShape(index, items.size),
      mediaMetadata = mediaMetadata,
      isPlaying = isPlaying,
      backgroundColor = itemBackground,
      onClick = { onItemClick(item) },
      onLongClick = { onItemLongClick(item) },
      onMoreClick = { onMoreClick(item) },
      modifier = Modifier.animateItem(),
    )
  }
}

private fun LazyListScope.suggestionSectionHeader(
  key: String,
  titleRes: Int,
  topPadding: Dp,
  bottomPadding: Dp,
) {
  item(key = key, contentType = "suggestion_header") {
    val colors = SonanceStageTokens.colors
    Text(
      text = stringResource(titleRes).uppercase(),
      style = SonanceStageTokens.type.microTag,
      color = colors.accent,
      modifier =
        Modifier
          .padding(start = 4.dp, top = topPadding, bottom = bottomPadding)
          .semantics { liveRegion = LiveRegionMode.Polite }
          .animateItem(),
    )
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SuggestedResultRow(
  item: YTItem,
  shape: Shape,
  mediaMetadata: MediaMetadata?,
  isPlaying: Boolean,
  backgroundColor: Color,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  onMoreClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isActive =
    when (item) {
      is SongItem -> mediaMetadata?.id == item.id
      is AlbumItem -> mediaMetadata?.album?.id == item.id
      else -> false
    }

  YouTubeListItem(
    item = item,
    isActive = isActive,
    isPlaying = isPlaying,
    shape = shape,
    trailingContent = {
      IconButton(onClick = onMoreClick) {
        Icon(
          painter = painterResource(R.drawable.more_vert),
          contentDescription = "Opsi",
        )
      }
    },
    modifier =
      modifier
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        .background(backgroundColor, shape),
  )
}

private fun handleSuggestedItemClick(
  item: YTItem,
  allItems: List<YTItem>,
  query: String,
  mediaMetadata: MediaMetadata?,
  playerConnection: PlayerConnection,
  navController: NavController,
  onDismiss: () -> Unit,
) {
  when (item) {
    is SongItem -> {
      if (item.id == mediaMetadata?.id) {
        playerConnection.togglePlayPause()
      } else {
        val allSongs = allItems.filterIsInstance<SongItem>()
        if (allSongs.size > 1) {
          val startIndex = allSongs.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
          playerConnection.playQueue(
            ListQueue(
              title = query,
              items = allSongs.map { it.toMediaItem() },
              startIndex = startIndex,
              preloadItem = item.toMediaMetadata(),
            )
          )
        } else {
          playerConnection.playQueue(YouTubeQueue.radio(item.toMediaMetadata()))
        }
        onDismiss()
      }
    }
    is AlbumItem -> {
      navController.navigate("album/${item.id}")
      onDismiss()
    }
    is ArtistItem -> {
      navController.navigate("artist/${item.id}")
      onDismiss()
    }
    is PlaylistItem -> {
      navController.navigate("online_playlist/${item.id}")
      onDismiss()
    }
  }
}

private fun showSuggestionItemMenu(
  menuState: MenuState,
  navController: NavController,
  coroutineScope: CoroutineScope,
  item: YTItem,
  onDismissSearch: () -> Unit,
) {
  val dismissBoth = {
    menuState.dismiss()
    onDismissSearch()
  }

  menuState.show {
    when (item) {
      is SongItem ->
        YouTubeSongMenu(
          song = item,
          navController = navController,
          onDismiss = dismissBoth,
        )
      is AlbumItem ->
        YouTubeAlbumMenu(
          albumItem = item,
          navController = navController,
          onDismiss = dismissBoth,
        )
      is ArtistItem ->
        YouTubeArtistMenu(
          artist = item,
          onDismiss = dismissBoth,
        )
      is PlaylistItem ->
        YouTubePlaylistMenu(
          playlist = item,
          coroutineScope = coroutineScope,
          onDismiss = dismissBoth,
        )
    }
  }
}

@Composable
fun SuggestionItem(
  modifier: Modifier = Modifier,
  query: String,
  online: Boolean,
  shape: Shape,
  onClick: () -> Unit,
  onDelete: () -> Unit = {},
  onFillTextField: () -> Unit,
  pureBlack: Boolean,
) {
  val colors = SonanceStageTokens.colors

  StageSurfaceRow(
    onClick = onClick,
    shape = shape,
    modifier = modifier.windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal)),
  ) {
    Icon(
      painterResource(if (online) R.drawable.search else R.drawable.history),
      contentDescription = null,
      tint = colors.accent,
      modifier = Modifier.size(18.dp),
    )

    Column(
      modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
    ) {
      Text(
        text = query,
        style = SonanceStageTokens.type.labelStrong,
        color = colors.inkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = if (online) "Saran katalog" else "Riwayat lokal",
        style = SonanceStageTokens.type.microTag,
        color = colors.inkMuted,
      )
    }

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      if (!online) {
        StageKeyButton(
          contentDescription = "Hapus riwayat",
          onClick = onDelete,
          size = 34.dp,
          shape = SonanceStageTokens.shapes.tag,
        ) {
          Icon(
            painter = painterResource(R.drawable.close),
            contentDescription = null,
            modifier = Modifier.size(15.dp),
          )
        }
      }

      StageKeyButton(
        contentDescription = "Isi kotak pencarian",
        onClick = onFillTextField,
        size = 34.dp,
        shape = SonanceStageTokens.shapes.tag,
      ) {
        Icon(
          painter = painterResource(R.drawable.arrow_top_left),
          contentDescription = null,
          modifier = Modifier.size(15.dp),
        )
      }
    }
  }
}
