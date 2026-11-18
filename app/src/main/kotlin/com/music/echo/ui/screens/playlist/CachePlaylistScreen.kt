package echo.music.iad1tya.ui.screens.playlist

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEachReversed
import androidx.compose.ui.util.fastSumBy
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.HideExplicitKey
import echo.music.iad1tya.constants.SongSortDescendingKey
import echo.music.iad1tya.constants.SongSortType
import echo.music.iad1tya.constants.SongSortTypeKey
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.playback.ExoDownloadService
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.ui.component.DraggableScrollbar
import echo.music.iad1tya.ui.component.EmptyPlaceholder
import echo.music.iad1tya.ui.component.ExpandableText
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.SongListItem
import echo.music.iad1tya.ui.component.SortHeader
import echo.music.iad1tya.ui.component.reactiveTouchLoop
import echo.music.iad1tya.ui.menu.CachePlaylistMenu
import echo.music.iad1tya.ui.menu.SelectionSongMenu
import echo.music.iad1tya.ui.menu.SongMenu
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.ui.theme.SonanceColors
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.listItemShape
import echo.music.iad1tya.utils.makeTimeString
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference
import echo.music.iad1tya.viewmodels.CachePlaylistViewModel
import java.time.LocalDateTime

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

  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
  val cachedSongs by viewModel.cachedSongs.collectAsState()

  val (sortType, onSortTypeChange) =
    rememberEnumPreference(SongSortTypeKey, SongSortType.CREATE_DATE)
  val (sortDescending, onSortDescendingChange) = rememberPreference(SongSortDescendingKey, true)
  val hideExplicit by rememberPreference(key = HideExplicitKey, defaultValue = false)

  val sortedSongs =
    remember(cachedSongs, sortType, sortDescending) {
      val sorted =
        when (sortType) {
          SongSortType.CREATE_DATE ->
            cachedSongs.sortedBy { it.song.dateDownload ?: LocalDateTime.MIN }
          SongSortType.NAME -> cachedSongs.sortedBy { it.song.title }
          SongSortType.ARTIST ->
            cachedSongs.sortedBy { song -> song.artists.joinToString(separator = "") { it.name } }
          SongSortType.PLAY_TIME -> cachedSongs.sortedBy { it.song.totalPlayTime }
        }
      if (sortDescending) sorted.reversed() else sorted
    }

  var inSelectMode by rememberSaveable { mutableStateOf(false) }
  val selection =
    rememberSaveable(
      saver =
        listSaver<MutableList<String>, String>(
          save = { it.toList() },
          restore = { it.toMutableStateList() }
        )
    ) {
      mutableStateListOf()
    }
  val onExitSelectionMode = {
    inSelectMode = false
    selection.clear()
  }

  var isSearching by remember { mutableStateOf(false) }
  var query by remember { mutableStateOf(TextFieldValue()) }
  val focusRequester = remember { FocusRequester() }
  val lazyListState = rememberLazyListState()

  LaunchedEffect(isSearching) {
    if (isSearching) {
      focusRequester.requestFocus()
    }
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
      if (filteredSongs.find { it.id == songId } == null) {
        selection.remove(songId)
      }
    }
  }

  val palette = LocalSonancePalette.current

  Box(
    modifier = Modifier.fillMaxSize().background(palette.background),
  ) {
    LazyColumn(
      state = lazyListState,
      contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
    ) {
      if (filteredSongs.isEmpty() && !isSearching) {
        item(key = "empty_placeholder") {
          EmptyPlaceholder(
            icon = R.drawable.music_note,
            text = stringResource(R.string.playlist_is_empty),
            modifier = Modifier.animateItem()
          )
        }
      }

      if (filteredSongs.isEmpty() && isSearching) {
        item(key = "no_results") {
          EmptyPlaceholder(
            icon = R.drawable.search,
            text = stringResource(R.string.no_results_found),
            modifier = Modifier.animateItem()
          )
        }
      } else {
        if (filteredSongs.isNotEmpty() && !isSearching) {
          item(key = "playlist_header") {
            CachePlaylistHeader(
              songs = filteredSongs,
              context = context,
              menuState = menuState,
              modifier = Modifier.animateItem()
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
                sortTypeText = { sortType ->
                  when (sortType) {
                    SongSortType.CREATE_DATE -> R.string.sort_by_create_date
                    SongSortType.NAME -> R.string.sort_by_name
                    SongSortType.ARTIST -> R.string.sort_by_artist
                    SongSortType.PLAY_TIME -> R.string.sort_by_play_time
                  }
                },
                modifier = Modifier.weight(1f),
              )
            }
          }
        }

        itemsIndexed(filteredSongs, key = { _, song -> song.id }) { index, song ->
          val onCheckedChange: (Boolean) -> Unit = {
            if (it) {
              selection.add(song.id)
            } else {
              selection.remove(song.id)
            }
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
                .animateItem()
                .combinedClickable(
                  onClick = {
                    if (inSelectMode) {
                      onCheckedChange(song.id !in selection)
                    } else if (song.id == mediaMetadata?.id) {
                      playerConnection.togglePlayPause()
                    } else {
                      playerConnection.playQueue(
                        ListQueue(
                          title = "Cache Songs",
                          items = cachedSongs.map { it.toMediaItem() },
                          startIndex = cachedSongs.indexOfFirst { it.id == song.id }
                        )
                      )
                    }
                  },
                  onLongClick = {
                    if (!inSelectMode) {
                      haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                      inSelectMode = true
                      onCheckedChange(true)
                    }
                  }
                )
                .animateItem()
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
      headerItems = 2
    )

    TopAppBar(
      colors =
        TopAppBarDefaults.topAppBarColors(
          containerColor = palette.background,
          titleContentColor = palette.textHigh,
          navigationIconContentColor = palette.textHigh,
          actionIconContentColor = palette.textHigh
        ),
      title = {
        when {
          inSelectMode -> {
            Text(
              text = pluralStringResource(R.plurals.n_song, selection.size, selection.size),
              style = MaterialTheme.typography.titleLarge,
              color = palette.textHigh
            )
          }
          isSearching -> {
            TextField(
              value = query,
              onValueChange = { query = it },
              placeholder = {
                Text(
                  text = stringResource(R.string.search),
                  style = MaterialTheme.typography.titleLarge,
                  color = palette.textLow
                )
              },
              singleLine = true,
              textStyle = MaterialTheme.typography.titleLarge.copy(color = palette.textHigh),
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
              colors =
                TextFieldDefaults.colors(
                  focusedContainerColor = Color.Transparent,
                  unfocusedContainerColor = Color.Transparent,
                  focusedIndicatorColor = Color.Transparent,
                  unfocusedIndicatorColor = Color.Transparent,
                  disabledIndicatorColor = Color.Transparent,
                  cursorColor = palette.accent,
                  focusedTextColor = palette.textHigh,
                  unfocusedTextColor = palette.textHigh
                ),
              modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
            )
          }
          else -> {
            Text(
              stringResource(R.string.cached_playlist),
              style = MaterialTheme.typography.titleLarge,
              color = palette.textHigh
            )
          }
        }
      },
      navigationIcon = {
        IconButton(
          modifier = Modifier.background(palette.card, CircleShape),
          onClick = {
            when {
              isSearching -> {
                isSearching = false
                query = TextFieldValue()
                focusManager.clearFocus()
              }
              inSelectMode -> {
                onExitSelectionMode()
              }
              else -> {
                navController.navigateUp()
              }
            }
          },
          onLongClick = {
            if (!isSearching && !inSelectMode) {
              navController.backToMain()
            }
          }
        ) {
          Icon(
            painter =
              painterResource(if (inSelectMode) R.drawable.close else R.drawable.arrow_back),
            contentDescription = null,
            tint = palette.textHigh
          )
        }
      },
      actions = {
        if (inSelectMode) {
          Checkbox(
            checked = selection.size == filteredSongs.size && selection.isNotEmpty(),
            onCheckedChange = {
              if (selection.size == filteredSongs.size) {
                selection.clear()
              } else {
                selection.clear()
                selection.addAll(filteredSongs.map { it.id })
              }
            }
          )
          IconButton(
            modifier = Modifier.background(palette.card, CircleShape),
            enabled = selection.isNotEmpty(),
            onClick = {
              menuState.show {
                SelectionSongMenu(
                  songSelection = filteredSongs.filter { it.id in selection },
                  onDismiss = menuState::dismiss,
                  clearAction = onExitSelectionMode
                )
              }
            }
          ) {
            Icon(
              painter = painterResource(R.drawable.more_vert),
              contentDescription = null,
              tint = palette.textHigh
            )
          }
        } else if (!isSearching) {
          IconButton(
            modifier = Modifier.background(palette.card, CircleShape),
            onClick = { isSearching = true }
          ) {
            Icon(
              painter = painterResource(R.drawable.search),
              contentDescription = null,
              tint = palette.textHigh
            )
          }
        }
      }
    )
  }
}

@Composable
private fun CachePlaylistHeader(
  songs: List<Song>,
  context: android.content.Context,
  menuState: echo.music.iad1tya.ui.component.MenuState,
  modifier: Modifier = Modifier
) {
  val playerConnection = LocalPlayerConnection.current ?: return
  val palette = LocalSonancePalette.current
  val cacheLength = remember(songs) { songs.fastSumBy { it.song.duration ?: 0 } }

  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)
  ) {
    // Split Sleeve Row: Cover on left, Metadata on right
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(16.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Box(
        modifier =
          Modifier.size(126.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(0.5.dp, palette.border, RoundedCornerShape(12.dp))
            .background(palette.card),
        contentAlignment = Alignment.Center
      ) {
        if (songs.isNotEmpty() && !songs.firstOrNull()?.thumbnailUrl.isNullOrEmpty()) {
          AsyncImage(
            model = songs.firstOrNull()?.thumbnailUrl,
            contentDescription = null,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
          )
        } else {
          Icon(
            painter = painterResource(R.drawable.cached),
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = palette.accent
          )
        }
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.Center
      ) {
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = palette.accent.copy(alpha = 0.12f),
          border = BorderStroke(0.5.dp, palette.accent.copy(alpha = 0.3f))
        ) {
          Text(
            text = "CACHE LOKAL",
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = FontFamily.Monospace,
              fontSize = 9.sp,
              fontWeight = FontWeight.Bold
            ),
            color = palette.accent,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
          )
        }

        Spacer(Modifier.height(6.dp))

        Text(
          text = stringResource(R.string.cached_playlist),
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          color = palette.textHigh,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(4.dp))

        Text(
          text = buildString {
            append(pluralStringResource(R.plurals.n_song, songs.size, songs.size))
            if (cacheLength > 0) {
              append(" • ")
              append(makeTimeString(cacheLength * 1000L))
            }
          },
          style = MaterialTheme.typography.bodySmall,
          color = palette.textLow
        )
      }
    }

    Spacer(Modifier.height(14.dp))

    // Tactile Command Deck Row (42dp)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Button(
        onClick = {
          playerConnection.playQueue(
            ListQueue(
              title = context.getString(R.string.cached_playlist),
              items = songs.map { it.toMediaItem() },
            )
          )
        },
        shape = RoundedCornerShape(21.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = palette.accent,
            contentColor = SonanceColors.ObsidianBlack
          ),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
        modifier = Modifier.height(42.dp).weight(1f).reactiveTouchLoop()
      ) {
        Row(
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            painter = painterResource(R.drawable.play),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = SonanceColors.ObsidianBlack
          )
          Spacer(Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.play),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = SonanceColors.ObsidianBlack
          )
        }
      }

      Button(
        onClick = {
          playerConnection.playQueue(
            ListQueue(
              title = context.getString(R.string.cached_playlist),
              items = songs.shuffled().map { it.toMediaItem() },
            )
          )
        },
        shape = RoundedCornerShape(21.dp),
        border = BorderStroke(0.5.dp, palette.border),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = palette.card,
            contentColor = palette.textHigh
          ),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
        modifier = Modifier.height(42.dp).weight(1f).reactiveTouchLoop()
      ) {
        Row(
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            painter = painterResource(R.drawable.shuffle),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = palette.textHigh
          )
          Spacer(Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.shuffle),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = palette.textHigh,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }

      Surface(
        onClick = {
          menuState.show {
            CachePlaylistMenu(
              downloadState = Download.STATE_STOPPED,
              onQueue = { playerConnection.addToQueue(songs.map { it.toMediaItem() }) },
              onDownload = {
                songs.forEach { song ->
                  val downloadRequest =
                    DownloadRequest.Builder(song.id, song.id.toUri())
                      .setCustomCacheKey(song.id)
                      .setData(song.title.toByteArray())
                      .build()
                  DownloadService.sendAddDownload(
                    context,
                    ExoDownloadService::class.java,
                    downloadRequest,
                    false,
                  )
                }
              },
              onDismiss = { menuState.dismiss() }
            )
          }
        },
        shape = CircleShape,
        color = palette.card,
        border = BorderStroke(0.5.dp, palette.border),
        modifier = Modifier.size(42.dp).reactiveTouchLoop()
      ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Icon(
            painter = painterResource(R.drawable.more_vert),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = palette.textHigh
          )
        }
      }
    }
  }
}
