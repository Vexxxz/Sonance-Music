package echo.music.iad1tya.ui.screens.playlist

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.ui.component.reactiveTouchLoop
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.ui.theme.SonanceColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachReversed
import androidx.compose.ui.util.fastSumBy
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import echo.music.iad1tya.LocalDownloadUtil
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.MyTopFilter
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.playback.DownloadUtil
import echo.music.iad1tya.playback.ExoDownloadService
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.ui.component.DefaultDialog
import echo.music.iad1tya.ui.component.DraggableScrollbar
import echo.music.iad1tya.ui.component.EmptyPlaceholder
import echo.music.iad1tya.ui.component.ExpandableText
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.SongListItem
import echo.music.iad1tya.ui.component.SortHeader
import echo.music.iad1tya.ui.menu.SelectionSongMenu
import echo.music.iad1tya.ui.menu.SongMenu
import echo.music.iad1tya.ui.menu.TopPlaylistMenu
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.listItemShape
import echo.music.iad1tya.utils.makeTimeString
import echo.music.iad1tya.viewmodels.BottomPlaylistViewModel

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun BottomPlaylistScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  viewModel: BottomPlaylistViewModel = hiltViewModel(),
) {
  val context = LocalContext.current
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current
  val focusManager = LocalFocusManager.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
  val maxSize = viewModel.bottom

  val songs by viewModel.bottomSongs.collectAsState(null)
  val mutableSongs = remember { mutableStateListOf<Song>() }

  val likeLength = remember(songs) { songs?.fastSumBy { it.song.duration } ?: 0 }

  var isSearching by remember { mutableStateOf(false) }
  var query by remember { mutableStateOf(TextFieldValue()) }
  val focusRequester = remember { FocusRequester() }

  LaunchedEffect(isSearching) {
    if (isSearching) {
      focusRequester.requestFocus()
    }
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

  val filteredSongs =
    remember(songs, query) {
      if (query.text.isEmpty()) songs ?: emptyList()
      else
        songs?.filter { song ->
          song.title.contains(query.text, true) ||
            song.artists.any { it.name.contains(query.text, true) }
        } ?: emptyList()
    }

  LaunchedEffect(filteredSongs) {
    selection.fastForEachReversed { songId ->
      if (filteredSongs.find { it.id == songId } == null) {
        selection.remove(songId)
      }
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

  val sortType by viewModel.bottomPeriod.collectAsState()
  val name = stringResource(R.string.my_bottom) + " $maxSize"

  val downloadUtil = LocalDownloadUtil.current
  var downloadState by remember { mutableIntStateOf(Download.STATE_STOPPED) }

  LaunchedEffect(songs) {
    mutableSongs.apply {
      clear()
      songs?.let { addAll(it) }
    }
    if (songs.isNullOrEmpty()) {
      downloadState = Download.STATE_STOPPED
      return@LaunchedEffect
    }
    downloadUtil.downloads.collect { downloads ->
      downloadState = DownloadUtil.computeDownloadState(songs?.map { it.song.id }, downloads)
    }
  }

  var showRemoveDownloadDialog by remember { mutableStateOf(false) }

  if (showRemoveDownloadDialog) {
    DefaultDialog(
      onDismiss = { showRemoveDownloadDialog = false },
      content = {
        Text(
          text = stringResource(R.string.remove_download_playlist_confirm, name),
          style = MaterialTheme.typography.bodyLarge,
          modifier = Modifier.padding(horizontal = 18.dp),
        )
      },
      buttons = {
        TextButton(
          onClick = { showRemoveDownloadDialog = false },
        ) {
          Text(text = stringResource(android.R.string.cancel))
        }

        TextButton(
          onClick = {
            showRemoveDownloadDialog = false
            songs!!.forEach { song ->
              DownloadService.sendRemoveDownload(
                context,
                ExoDownloadService::class.java,
                song.song.id,
                false,
              )
            }
          },
        ) {
          Text(text = stringResource(android.R.string.ok))
        }
      },
    )
  }

  val state = rememberLazyListState()
  val palette = LocalSonancePalette.current

  Box(
    modifier = Modifier.fillMaxSize().background(palette.background),
  ) {
    LazyColumn(
      state = state,
      contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
    ) {
      if (songs != null) {
        if (songs!!.isEmpty()) {
          item(key = "empty_placeholder") {
            EmptyPlaceholder(
              icon = R.drawable.music_note,
              text = stringResource(R.string.playlist_is_empty),
            )
          }
        } else {
          if (!isSearching) {
            item(key = "playlist_header") {
              BottomPlaylistHeader(
                name = name,
                songs = songs!!,
                likeLength = likeLength,
                downloadState = downloadState,
                onShowRemoveDownloadDialog = { showRemoveDownloadDialog = true },
                menuState = menuState,
                modifier = Modifier.animateItem()
              )
            }
          }

          item(key = "songs_header") {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
            ) {
              SortHeader(
                sortType = sortType,
                sortDescending = false,
                onSortTypeChange = { viewModel.bottomPeriod.value = it },
                onSortDescendingChange = {},
                sortTypeText = { sortType ->
                  when (sortType) {
                    MyTopFilter.ALL_TIME -> R.string.all_time
                    MyTopFilter.DAY -> R.string.past_24_hours
                    MyTopFilter.WEEK -> R.string.past_week
                    MyTopFilter.MONTH -> R.string.past_month
                    MyTopFilter.YEAR -> R.string.past_year
                  }
                },
                modifier = Modifier.weight(1f),
                showDescending = false,
              )
            }
          }
        }
      }

      if (filteredSongs.isNotEmpty()) {
        itemsIndexed(
          items = filteredSongs,
          key = { _, song -> song.id },
        ) { index, song ->
          val onCheckedChange: (Boolean) -> Unit = {
            if (it) {
              selection.add(song.id)
            } else {
              selection.remove(song.id)
            }
          }

          SongListItem(
            song = song,
            isActive = song.song.id == mediaMetadata?.id,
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
                      )
                    }
                  },
                ) {
                  Icon(
                    painter = painterResource(R.drawable.more_vert),
                    contentDescription = null,
                  )
                }
              }
            },
            modifier =
              Modifier.fillMaxWidth()
                .combinedClickable(
                  onClick = {
                    if (inSelectMode) {
                      onCheckedChange(song.id !in selection)
                    } else if (song.song.id == mediaMetadata?.id) {
                      playerConnection.togglePlayPause()
                    } else {
                      playerConnection.playQueue(
                        ListQueue(
                          title = name,
                          items = songs!!.map { it.toMediaItem() },
                          startIndex = songs!!.indexOfFirst { it.id == song.id }
                        ),
                      )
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
                .animateItem()
          )
        }
      }
      item(key = "bottom_spacer") { Spacer(Modifier.height(35.dp)) }
    }

    DraggableScrollbar(
      modifier =
        Modifier.padding(
            LocalPlayerAwareWindowInsets.current.union(WindowInsets.ime).asPaddingValues()
          )
          .align(Alignment.CenterEnd),
      scrollState = state,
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
            Text(text = name, style = MaterialTheme.typography.titleLarge, color = palette.textHigh)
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
                  clearAction = onExitSelectionMode,
                )
              }
            },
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
private fun BottomPlaylistHeader(
  name: String,
  songs: List<Song>,
  likeLength: Int,
  downloadState: Int,
  onShowRemoveDownloadDialog: () -> Unit,
  menuState: echo.music.iad1tya.ui.component.MenuState,
  modifier: Modifier = Modifier
) {
  val playerConnection = LocalPlayerConnection.current ?: return
  val context = LocalContext.current
  val downloadUtil = LocalDownloadUtil.current
  val palette = LocalSonancePalette.current

  val totalDuration = remember(songs, likeLength) {
    if (likeLength > 0) likeLength else songs.fastSumBy { it.song.duration }
  }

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
        if (songs.isNotEmpty() && !songs[0].thumbnailUrl.isNullOrEmpty()) {
          AsyncImage(
            model = songs[0].thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
          )
        } else {
          Icon(
            painter = painterResource(R.drawable.queue_music),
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
            text = "STATISTIK",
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
          text = name,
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
            if (totalDuration > 0) {
              append(" • ")
              append(makeTimeString(totalDuration * 1000L))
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
              title = name,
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
              title = name,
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
          val downloads = downloadUtil.downloads.value
          val missingSongs =
            songs.filter { song -> !DownloadUtil.hasDownload(song.id, downloads) }
          if (missingSongs.isNotEmpty()) {
            missingSongs.forEach { song ->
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
          } else if (downloadState == Download.STATE_COMPLETED) {
            onShowRemoveDownloadDialog()
          } else {
            songs.forEach { song ->
              DownloadService.sendRemoveDownload(
                context,
                ExoDownloadService::class.java,
                song.id,
                false,
              )
            }
          }
        },
        shape = CircleShape,
        color = palette.card,
        border = BorderStroke(0.5.dp, palette.border),
        modifier = Modifier.size(42.dp).reactiveTouchLoop()
      ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Icon(
            painter =
              painterResource(
                if (downloadState == Download.STATE_COMPLETED) R.drawable.offline
                else R.drawable.download
              ),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = if (downloadState == Download.STATE_COMPLETED) palette.accent else palette.textHigh
          )
        }
      }

      Surface(
        onClick = {
          menuState.show {
            TopPlaylistMenu(
              downloadState = downloadState,
              onQueue = { playerConnection.addToQueue(songs.map { it.toMediaItem() }) },
              onDownload = {
                val downloads = downloadUtil.downloads.value
                val missingSongs =
                  songs.filter { song -> !DownloadUtil.hasDownload(song.id, downloads) }
                if (missingSongs.isNotEmpty()) {
                  missingSongs.forEach { song ->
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
                } else if (downloadState == Download.STATE_COMPLETED) {
                  onShowRemoveDownloadDialog()
                } else {
                  songs.forEach { song ->
                    DownloadService.sendRemoveDownload(
                      context,
                      ExoDownloadService::class.java,
                      song.id,
                      false,
                    )
                  }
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
