package vex.sonance.app.ui.screens.playlist

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachReversed
import androidx.compose.ui.util.fastSumBy
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.media3.exoplayer.offline.Download
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import java.time.LocalDateTime
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.SongSortDescendingKey
import vex.sonance.app.constants.SongSortType
import vex.sonance.app.constants.SongSortTypeKey
import vex.sonance.app.db.entities.Song
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.playback.queues.ListQueue
import vex.sonance.app.ui.component.DraggableScrollbar
import vex.sonance.app.ui.component.EmptyPlaceholder
import vex.sonance.app.ui.component.LibraryEmptyCard
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.MenuState
import vex.sonance.app.ui.component.SongListItem
import vex.sonance.app.ui.component.SortHeader
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.menu.CachePlaylistMenu
import vex.sonance.app.ui.menu.SelectionSongMenu
import vex.sonance.app.ui.menu.SongMenu
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.ui.utils.backToMain
import vex.sonance.app.utils.listItemShape
import vex.sonance.app.utils.makeTimeString
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.viewmodels.CachePlaylistViewModel

/** Screen displaying songs stored in the local playback cache. */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CachePlaylistScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  viewModel: CachePlaylistViewModel = hiltViewModel(),
) {
  val context = LocalContext.current
  val menuState = LocalMenuState.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val haptic = LocalHapticFeedback.current
  val focusManager = LocalFocusManager.current
  val colors = SonanceStageTokens.colors

  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
  val cachedSongs by viewModel.cachedSongs.collectAsState()

  val (sortType, onSortTypeChange) =
    rememberEnumPreference(SongSortTypeKey, SongSortType.CREATE_DATE)
  val (sortDescending, onSortDescendingChange) = rememberPreference(SongSortDescendingKey, true)

  val sortedSongs =
    remember(cachedSongs, sortType, sortDescending) {
      val ordered =
        when (sortType) {
          SongSortType.CREATE_DATE ->
            cachedSongs.sortedBy { it.song.dateDownload ?: LocalDateTime.MIN }
          SongSortType.NAME -> cachedSongs.sortedBy { it.song.title }
          SongSortType.ARTIST ->
            cachedSongs.sortedBy { song -> song.artists.joinToString(separator = "") { it.name } }
          SongSortType.PLAY_TIME -> cachedSongs.sortedBy { it.song.totalPlayTime }
        }
      if (sortDescending) ordered.reversed() else ordered
    }

  var inSelectMode by rememberSaveable { mutableStateOf(false) }
  val selection = rememberPlaylistSelection<String>()
  val onExitSelectionMode = {
    inSelectMode = false
    selection.clear()
  }

  var isSearching by remember { mutableStateOf(false) }
  var query by remember { mutableStateOf(TextFieldValue()) }
  val focusRequester = remember { FocusRequester() }
  val lazyListState = rememberLazyListState()

  LaunchedEffect(isSearching) {
    if (isSearching) focusRequester.requestFocus()
  }

  if (isSearching) {
    BackHandler {
      isSearching = false
      query = TextFieldValue()
    }
  } else if (inSelectMode) {
    BackHandler(onBack = onExitSelectionMode)
  }

  val filteredSongs =
    remember(sortedSongs, query) {
      if (query.text.isEmpty()) sortedSongs
      else
        sortedSongs.filter { song ->
          song.title.contains(query.text, true) ||
            song.artists.any { it.name.contains(query.text, true) }
        }
    }

  LaunchedEffect(filteredSongs) {
    selection.fastForEachReversed { songId ->
      if (filteredSongs.none { it.id == songId }) selection.remove(songId)
    }
  }

  Box(modifier = Modifier.fillMaxSize().background(colors.canvas)) {
    ThematicFullPageBackground(modifier = Modifier.fillMaxSize())
    LazyColumn(
      state = lazyListState,
      contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
    ) {
      if (filteredSongs.isEmpty() && !isSearching) {
        item(key = "empty_placeholder") {
          Box(
            modifier = Modifier.fillParentMaxSize().padding(bottom = 80.dp),
            contentAlignment = Alignment.Center,
          ) {
            LibraryEmptyCard(
              icon = R.drawable.cached,
              title = stringResource(R.string.cached_playlist),
              subtitle = stringResource(R.string.cached_playlist_empty),
              modifier = Modifier.animateItem(),
            )
          }
        }
      }

      if (filteredSongs.isEmpty() && isSearching) {
        item(key = "no_results") {
          EmptyPlaceholder(
            icon = R.drawable.search,
            text = stringResource(R.string.no_results_found),
            modifier = Modifier.animateItem(),
          )
        }
      } else {
        if (filteredSongs.isNotEmpty() && !isSearching) {
          item(key = "playlist_header") {
            CachePlaylistHeader(
              songs = filteredSongs,
              context = context,
              menuState = menuState,
              modifier = Modifier.animateItem(),
            )
          }
        }

        if (filteredSongs.isNotEmpty()) {
          item(key = "sort_header") {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(start = 16.dp).animateItem(),
            ) {
              SortHeader(
                sortType = sortType,
                sortDescending = sortDescending,
                onSortTypeChange = onSortTypeChange,
                onSortDescendingChange = onSortDescendingChange,
                sortTypeText = ::songSortTypeLabelRes,
                modifier = Modifier.weight(1f),
              )
            }
          }
        }

        itemsIndexed(filteredSongs, key = { index, song -> "${index}_${song.id}" }) { index, song ->
          val onCheckedChange: (Boolean) -> Unit = { checked ->
            if (checked) selection.add(song.id) else selection.remove(song.id)
          }
          SongListItem(
            song = song,
            isActive = song.id == mediaMetadata?.id,
            isPlaying = isPlaying,
            showInLibraryIcon = true,
            shape = listItemShape(index, filteredSongs.size),
            trailingContent = {
              if (inSelectMode) {
                Checkbox(checked = song.id in selection, onCheckedChange = onCheckedChange)
              } else {
                IconButton(
                  onClick = {
                    menuState.show {
                      SongMenu(
                        originalSong = song,
                        navController = navController,
                        onDismiss = menuState::dismiss,
                        isFromCache = true,
                      )
                    }
                  }
                ) {
                  Icon(painter = painterResource(R.drawable.more_vert), contentDescription = null)
                }
              }
            },
            modifier =
              Modifier.fillMaxWidth()
                .combinedClickable(
                  onClick = {
                    when {
                      inSelectMode -> onCheckedChange(song.id !in selection)
                      song.id == mediaMetadata?.id -> playerConnection.togglePlayPause()
                      else -> {
                        playerConnection.playQueue(
                          ListQueue(
                            title = "Cache Songs",
                            items = cachedSongs.map { it.toMediaItem() },
                            startIndex = cachedSongs.indexOfFirst { it.id == song.id },
                          )
                        )
                      }
                    }
                  },
                  onLongClick = {
                    if (!inSelectMode) {
                      haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                      inSelectMode = true
                      onCheckedChange(true)
                    }
                  },
                )
                .animateItem(),
          )
        }

        item(key = "bottom_spacer") { Spacer(Modifier.height(50.dp)) }
      }
    }

    DraggableScrollbar(
      modifier =
        Modifier.padding(
            LocalPlayerAwareWindowInsets.current.union(WindowInsets.ime).asPaddingValues()
          )
          .align(Alignment.CenterEnd),
      scrollState = lazyListState,
      headerItems = if (isSearching) 1 else 2,
    )

    TopAppBar(
      colors =
        TopAppBarDefaults.topAppBarColors(
          containerColor = colors.tray.copy(alpha = 0.94f),
          titleContentColor = colors.inkPrimary,
          navigationIconContentColor = colors.inkPrimary,
          actionIconContentColor = colors.inkPrimary,
        ),
      title = {
        when {
          inSelectMode ->
            Text(
              text = pluralStringResource(R.plurals.n_song, selection.size, selection.size),
              style = SonanceStageTokens.type.stageTitle,
              color = colors.inkPrimary,
            )
          isSearching ->
            PlaylistSearchTextField(
              query = query,
              onQueryChange = { query = it },
              focusRequester = focusRequester,
            )
          else ->
            Text(
              text = stringResource(R.string.cached_playlist),
              style = SonanceStageTokens.type.stageTitle,
              color = colors.inkPrimary,
            )
        }
      },
      navigationIcon = {
        StageKeyButton(
          contentDescription = "Kembali",
          size = 40.dp,
          shape = SonanceStageTokens.shapes.orb,
          modifier = Modifier.padding(start = 8.dp),
          onClick = {
            when {
              isSearching -> {
                isSearching = false
                query = TextFieldValue()
                focusManager.clearFocus()
              }
              inSelectMode -> onExitSelectionMode()
              else -> navController.navigateUp()
            }
          },
        ) {
          Icon(
            painter =
              painterResource(if (inSelectMode) R.drawable.close else R.drawable.arrow_back),
            contentDescription = null,
            tint = colors.inkPrimary,
            modifier = Modifier.size(18.dp),
          )
        }
      },
      actions = {
        if (inSelectMode) {
          Checkbox(
            checked = selection.size == filteredSongs.size && selection.isNotEmpty(),
            onCheckedChange = {
              val allSelected = selection.size == filteredSongs.size
              selection.clear()
              if (!allSelected) selection.addAll(filteredSongs.map { it.id })
            },
          )
          StageKeyButton(
            contentDescription = "Opsi pilihan",
            enabled = selection.isNotEmpty(),
            size = 40.dp,
            shape = SonanceStageTokens.shapes.orb,
            modifier = Modifier.padding(end = 8.dp),
            onClick = {
              menuState.show {
                SelectionSongMenu(
                  songSelection = filteredSongs.filter { it.id in selection },
                  onDismiss = menuState::dismiss,
                  clearAction = onExitSelectionMode,
                )
              }
            },
          ) {
            Icon(
              painter = painterResource(R.drawable.more_vert),
              contentDescription = null,
              tint = colors.inkPrimary,
              modifier = Modifier.size(18.dp),
            )
          }
        } else if (!isSearching) {
          StageKeyButton(
            contentDescription = stringResource(R.string.search),
            size = 40.dp,
            shape = SonanceStageTokens.shapes.orb,
            modifier = Modifier.padding(end = 8.dp),
            onClick = { isSearching = true },
          ) {
            Icon(
              painter = painterResource(R.drawable.search),
              contentDescription = null,
              tint = colors.inkPrimary,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      },
    )
  }
}

@Composable
private fun CachePlaylistHeader(
  songs: List<Song>,
  context: Context,
  menuState: MenuState,
  modifier: Modifier = Modifier,
) {
  val playerConnection = LocalPlayerConnection.current ?: return
  val colors = SonanceStageTokens.colors
  val cacheLength = remember(songs) { songs.fastSumBy { it.song.duration ?: 0 } }
  val title = stringResource(R.string.cached_playlist)

  PlaylistSplitSleeveHeader(
    badgeText = "CACHE LOKAL",
    title = title,
    subtitle =
      buildString {
        append(pluralStringResource(R.plurals.n_song, songs.size, songs.size))
        if (cacheLength > 0) {
          append(" • ")
          append(makeTimeString(cacheLength * 1000L))
        }
      },
    modifier = modifier,
    coverContent = {
      val thumb = songs.firstOrNull()?.thumbnailUrl
      if (!thumb.isNullOrEmpty()) {
        AsyncImage(
          model = thumb,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        Icon(
          painter = painterResource(R.drawable.cached),
          contentDescription = null,
          modifier = Modifier.size(48.dp),
          tint = colors.accent,
        )
      }
    },
    commandDeck = {
      PlaylistCommandDeck(
        onPlay = {
          playerConnection.playQueue(
            ListQueue(
              title = context.getString(R.string.cached_playlist),
              items = songs.map { it.toMediaItem() },
            )
          )
        },
        onShuffle = {
          playerConnection.playQueue(
            ListQueue(
              title = context.getString(R.string.cached_playlist),
              items = songs.shuffled().map { it.toMediaItem() },
            )
          )
        },
      ) {
        PlaylistCapsuleButton(
          onClick = {
            menuState.show {
              CachePlaylistMenu(
                downloadState = Download.STATE_STOPPED,
                onQueue = { playerConnection.addToQueue(songs.map { it.toMediaItem() }) },
                onDownload = { enqueuePlaylistDownloads(context, songs.map { it.id to it.title }) },
                onDismiss = { menuState.dismiss() },
              )
            }
          }
        ) {
          Icon(
            painter = painterResource(R.drawable.more_vert),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = colors.inkPrimary,
          )
        }
      }
    },
  )
}
