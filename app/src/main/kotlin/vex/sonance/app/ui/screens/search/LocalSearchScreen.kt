package vex.sonance.app.ui.screens.search

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import kotlinx.coroutines.flow.drop
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.CONTENT_TYPE_LIST
import vex.sonance.app.db.entities.Album
import vex.sonance.app.db.entities.Artist
import vex.sonance.app.db.entities.LocalItem
import vex.sonance.app.db.entities.Playlist
import vex.sonance.app.db.entities.Song
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.playback.queues.ListQueue
import vex.sonance.app.ui.component.AlbumListItem
import vex.sonance.app.ui.component.ArtistListItem
import vex.sonance.app.ui.component.EmptyPlaceholder
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.PlaylistListItem
import vex.sonance.app.ui.component.SongListItem
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageSurfaceRow
import vex.sonance.app.ui.menu.SongMenu
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.listItemShape
import vex.sonance.app.viewmodels.LocalFilter
import vex.sonance.app.viewmodels.LocalSearchResult
import vex.sonance.app.viewmodels.LocalSearchViewModel

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LocalSearchScreen(
  query: String,
  navController: NavController,
  onDismiss: () -> Unit,
  isFromCache: Boolean = false,
  pureBlack: Boolean,
  viewModel: LocalSearchViewModel = hiltViewModel(),
) {
  val colors = SonanceStageTokens.colors
  val context = LocalContext.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val menuState = LocalMenuState.current
  val playerConnection = LocalPlayerConnection.current ?: return

  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
  val searchFilter by viewModel.filter.collectAsState()
  val result by viewModel.result.collectAsState()

  val lazyListState = rememberLazyListState()

  LaunchedEffect(Unit) {
    snapshotFlow { lazyListState.firstVisibleItemScrollOffset }
      .drop(1)
      .collect { keyboardController?.hide() }
  }

  LaunchedEffect(query) { viewModel.query.value = query }

  val windowInfo = LocalWindowInfo.current
  val isLandscape = windowInfo.containerSize.width > windowInfo.containerSize.height
  val backgroundColor = if (pureBlack) Color.Black else colors.canvas

  val showSongMenu: (Song) -> Unit = { song ->
    menuState.show {
      SongMenu(
        originalSong = song,
        navController = navController,
        onDismiss = {
          onDismiss()
          menuState.dismiss()
        },
        isFromCache = isFromCache,
      )
    }
  }

  LazyColumn(
    state = lazyListState,
    contentPadding =
      LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom).asPaddingValues(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier =
      Modifier
        .fillMaxSize()
        .background(backgroundColor)
        .let { base ->
          if (isLandscape) {
            base.windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
          } else {
            base
          }
        },
  ) {
    stickyHeader {
      LocalFilterChipsBar(
        currentFilter = searchFilter,
        backgroundColor = backgroundColor,
        onSelectFilter = { viewModel.filter.value = it },
      )
    }

    result.map.forEach { (category, items) ->
      if (result.filter == LocalFilter.ALL) {
        item(key = "header_${category.name}", contentType = "local_category_header") {
          LocalCategoryHeader(
            filter = category,
            itemCount = items.size,
            onClick = { viewModel.filter.value = category },
          )
        }
      }

      items(
        items = items.distinctBy { it.id },
        key = { it.id },
        contentType = { CONTENT_TYPE_LIST },
      ) { item ->
        LocalSearchItemRow(
          item = item,
          categoryItems = items,
          mediaMetadata = mediaMetadata,
          isPlaying = isPlaying,
          onSongClick = { song ->
            playLocalSearchSong(
              song = song,
              result = result,
              activeSongId = mediaMetadata?.id,
              queueTitle = context.getString(R.string.queue_searched_songs),
              playerConnection = playerConnection,
            )
          },
          onShowSongMenu = showSongMenu,
          onNavigate = { route ->
            onDismiss()
            navController.navigate(route)
          },
          modifier = Modifier.padding(horizontal = 16.dp).animateItem(),
        )
      }
    }

    if (result.query.isNotEmpty() && result.map.isEmpty()) {
      item(key = "no_result") {
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .padding(top = 36.dp)
              .semantics { liveRegion = LiveRegionMode.Polite },
          contentAlignment = Alignment.Center,
        ) {
          EmptyPlaceholder(
            icon = R.drawable.search,
            text = stringResource(R.string.no_results_found),
          )
        }
      }
    }
  }
}

@Composable
private fun LocalFilterChipsBar(
  currentFilter: LocalFilter,
  backgroundColor: Color,
  onSelectFilter: (LocalFilter) -> Unit,
) {
  val filters =
    listOf(
      LocalFilter.ALL to stringResource(R.string.filter_all),
      LocalFilter.SONG to stringResource(R.string.filter_songs),
      LocalFilter.ALBUM to stringResource(R.string.filter_albums),
      LocalFilter.ARTIST to stringResource(R.string.filter_artists),
      LocalFilter.PLAYLIST to stringResource(R.string.filter_playlists),
    )

  Surface(color = backgroundColor, modifier = Modifier.fillMaxWidth()) {
    LazyRow(
      modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      items(filters, key = { it.first.name }, contentType = { "local_filter" }) { (filter, label) ->
        val selected = currentFilter == filter
        StageActionButton(
          label = label,
          onClick = { onSelectFilter(filter) },
          tone = if (selected) StageButtonTone.Primary else StageButtonTone.Secondary,
          minHeight = 36.dp,
          shape = SonanceStageTokens.shapes.tag,
        )
      }
    }
  }
}

@Composable
private fun LocalCategoryHeader(
  filter: LocalFilter,
  itemCount: Int,
  onClick: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val labelRes = filter.sectionLabelRes() ?: return

  StageSurfaceRow(
    onClick = onClick,
    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    shape = SonanceStageTokens.shapes.control,
  ) {
    Text(
      text = stringResource(labelRes),
      style = SonanceStageTokens.type.sectionTitle,
      color = colors.inkPrimary,
      modifier = Modifier.weight(1f),
    )
    Surface(
      shape = SonanceStageTokens.shapes.tag,
      color = colors.accent.copy(alpha = 0.14f),
    ) {
      Text(
        text = "$itemCount",
        style = SonanceStageTokens.type.numericTabular,
        color = colors.accent,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
      )
    }
    Icon(
      painter = painterResource(R.drawable.navigate_next),
      contentDescription = null,
      tint = colors.inkMuted,
      modifier = Modifier.padding(start = 6.dp).size(18.dp),
    )
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LocalSearchItemRow(
  item: LocalItem,
  categoryItems: List<LocalItem>,
  mediaMetadata: MediaMetadata?,
  isPlaying: Boolean,
  onSongClick: (Song) -> Unit,
  onShowSongMenu: (Song) -> Unit,
  onNavigate: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  when (item) {
    is Song ->
      SongListItem(
        song = item,
        showInLibraryIcon = true,
        isActive = item.id == mediaMetadata?.id,
        isPlaying = isPlaying,
        shape = listItemShape(categoryItems.indexOfFirst { it.id == item.id }, categoryItems.size),
        trailingContent = {
          IconButton(onClick = { onShowSongMenu(item) }) {
            Icon(
              painter = painterResource(R.drawable.more_vert),
              contentDescription = "Opsi lagu",
            )
          }
        },
        modifier =
          modifier.combinedClickable(
            onClick = { onSongClick(item) },
            onLongClick = { onShowSongMenu(item) },
          ),
      )
    is Album ->
      AlbumListItem(
        album = item,
        isActive = item.id == mediaMetadata?.album?.id,
        isPlaying = isPlaying,
        modifier = modifier.clickable { onNavigate("album/${item.id}") },
      )
    is Artist ->
      ArtistListItem(
        artist = item,
        modifier = modifier.clickable { onNavigate("artist/${item.id}") },
      )
    is Playlist ->
      PlaylistListItem(
        playlist = item,
        modifier = modifier.clickable { onNavigate("local_playlist/${item.id}") },
      )
  }
}

private fun playLocalSearchSong(
  song: Song,
  result: LocalSearchResult,
  activeSongId: String?,
  queueTitle: String,
  playerConnection: PlayerConnection,
) {
  if (song.id == activeSongId) {
    playerConnection.togglePlayPause()
    return
  }

  val songs =
    result.map.getOrDefault(LocalFilter.SONG, emptyList()).filterIsInstance<Song>().map {
      it.toMediaItem()
    }
  playerConnection.playQueue(
    ListQueue(
      title = queueTitle,
      items = songs,
      startIndex = songs.indexOfFirst { it.mediaId == song.id },
    )
  )
}

private fun LocalFilter.sectionLabelRes(): Int? =
  when (this) {
    LocalFilter.SONG -> R.string.filter_songs
    LocalFilter.ALBUM -> R.string.filter_albums
    LocalFilter.ARTIST -> R.string.filter_artists
    LocalFilter.PLAYLIST -> R.string.filter_playlists
    LocalFilter.ALL -> null
  }
