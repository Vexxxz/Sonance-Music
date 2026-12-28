package vex.sonance.app.ui.screens.playlist

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEachReversed
import androidx.compose.ui.util.fastSumBy
import androidx.core.net.toUri
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import vex.sonance.app.LocalDownloadUtil
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.MyTopFilter
import vex.sonance.app.constants.SongSortType
import vex.sonance.app.db.entities.Song
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.playback.DownloadUtil
import vex.sonance.app.playback.ExoDownloadService
import vex.sonance.app.playback.queues.ListQueue
import vex.sonance.app.ui.component.DefaultDialog
import vex.sonance.app.ui.component.DraggableScrollbar
import vex.sonance.app.ui.component.EmptyPlaceholder
import vex.sonance.app.ui.component.IconButton as SonanceIconButton
import vex.sonance.app.ui.component.LibraryEmptyCard
import vex.sonance.app.ui.component.ListDialog
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.SongListItem
import vex.sonance.app.ui.component.SortHeader
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageInputField
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.menu.SelectionSongMenu
import vex.sonance.app.ui.menu.SongMenu
import vex.sonance.app.ui.menu.TopPlaylistMenu
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.ui.utils.backToMain
import vex.sonance.app.utils.listItemShape
import vex.sonance.app.utils.makeTimeString

@Composable
internal fun <K : Any> rememberPlaylistSelection(): SnapshotStateList<K> =
  rememberSaveable(
    saver =
      listSaver<SnapshotStateList<K>, K>(
        save = { it.toList() },
        restore = { it.toMutableStateList() },
      )
  ) {
    mutableStateListOf()
  }

internal fun songSortTypeLabelRes(sortType: SongSortType): Int =
  when (sortType) {
    SongSortType.CREATE_DATE -> R.string.sort_by_create_date
    SongSortType.NAME -> R.string.sort_by_name
    SongSortType.ARTIST -> R.string.sort_by_artist
    SongSortType.PLAY_TIME -> R.string.sort_by_play_time
  }

internal fun topFilterLabelRes(filter: MyTopFilter): Int =
  when (filter) {
    MyTopFilter.ALL_TIME -> R.string.all_time
    MyTopFilter.DAY -> R.string.past_24_hours
    MyTopFilter.WEEK -> R.string.past_week
    MyTopFilter.MONTH -> R.string.past_month
    MyTopFilter.YEAR -> R.string.past_year
  }

internal fun formatHoursMinutes(totalSeconds: Long): String {
  val hours = totalSeconds / 3600
  val minutes = (totalSeconds % 3600) / 60
  return if (hours > 0) "${hours}j ${minutes}m" else "${minutes}m"
}

internal fun enqueuePlaylistDownloads(context: Context, songs: List<Pair<String, String>>) {
  songs.forEach { (id, title) ->
    val request =
      DownloadRequest.Builder(id, id.toUri())
        .setCustomCacheKey(id)
        .setData(title.toByteArray())
        .build()
    DownloadService.sendAddDownload(context, ExoDownloadService::class.java, request, false)
  }
}

internal fun removePlaylistDownloads(context: Context, songIds: Iterable<String>) {
  songIds.forEach { id ->
    DownloadService.sendRemoveDownload(context, ExoDownloadService::class.java, id, false)
  }
}

internal fun syncPlaylistDownloads(
  context: Context,
  downloads: Map<String, Download>,
  songs: List<Pair<String, String>>,
  downloadState: Int,
  onShowRemoveDialog: (() -> Unit)? = null,
) {
  val missing = songs.filterNot { (id, _) -> DownloadUtil.hasDownload(id, downloads) }
  when {
    missing.isNotEmpty() -> enqueuePlaylistDownloads(context, missing)
    downloadState == Download.STATE_COMPLETED && onShowRemoveDialog != null -> onShowRemoveDialog()
    else -> removePlaylistDownloads(context, songs.map { it.first })
  }
}

@Composable
internal fun RemoveDownloadPlaylistDialog(
  playlistName: String,
  onDismiss: () -> Unit,
  onConfirm: () -> Unit,
) {
  DefaultDialog(
    onDismiss = onDismiss,
    content = {
      Text(
        text = stringResource(R.string.remove_download_playlist_confirm, playlistName),
        style = SonanceStageTokens.type.body,
        color = SonanceStageTokens.colors.inkPrimary,
        modifier = Modifier.padding(horizontal = 8.dp),
      )
    },
    buttons = {
      StageActionButton(
        label = stringResource(android.R.string.cancel),
        onClick = onDismiss,
        tone = StageButtonTone.Ghost,
        minHeight = 40.dp,
        shape = SonanceStageTokens.shapes.tag,
      )
      StageActionButton(
        label = stringResource(android.R.string.ok),
        onClick = onConfirm,
        tone = StageButtonTone.Danger,
        minHeight = 40.dp,
        shape = SonanceStageTokens.shapes.tag,
      )
    },
  )
}

@Composable
internal fun PlaylistSplitSleeveHeader(
  badgeText: String,
  title: String,
  subtitle: String,
  modifier: Modifier = Modifier,
  authorName: String? = null,
  badgeColor: Color = SonanceStageTokens.colors.accent,
  badgeBgAlpha: Float = 0.14f,
  badgeBorderAlpha: Float = 0.42f,
  coverModifier: Modifier = Modifier,
  coverContent: @Composable BoxScope.() -> Unit,
  commandDeck: @Composable () -> Unit,
) {
  val colors = SonanceStageTokens.colors

  Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(16.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier.size(126.dp)
            .clip(SonanceStageTokens.shapes.sleeve)
            .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.sleeve)
            .background(colors.sleeve)
            .then(coverModifier),
        contentAlignment = Alignment.Center,
        content = coverContent,
      )

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
        Surface(
          shape = SonanceStageTokens.shapes.tag,
          color = badgeColor.copy(alpha = badgeBgAlpha),
          border = BorderStroke(1.dp, badgeColor.copy(alpha = badgeBorderAlpha)),
        ) {
          Text(
            text = badgeText,
            style = SonanceStageTokens.type.microTag,
            color = badgeColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }

        Spacer(Modifier.height(7.dp))

        Text(
          text = title,
          style = SonanceStageTokens.type.stageTitle,
          color = colors.inkPrimary,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )

        if (!authorName.isNullOrBlank()) {
          Spacer(Modifier.height(3.dp))
          Text(
            text = authorName,
            style = SonanceStageTokens.type.caption,
            color = colors.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Spacer(Modifier.height(4.dp))

        Text(
          text = subtitle,
          style = SonanceStageTokens.type.numericTabular,
          color = colors.inkSecondary,
        )
      }
    }

    Spacer(Modifier.height(14.dp))

    commandDeck()
  }
}

@Composable
internal fun PlaylistCommandDeck(
  onPlay: () -> Unit,
  onShuffle: () -> Unit,
  playLabel: String = stringResource(R.string.play),
  @DrawableRes playIconRes: Int = R.drawable.play,
  enabled: Boolean = true,
  @Suppress("UNUSED_PARAMETER") boldLabels: Boolean = false,
  @Suppress("UNUSED_PARAMETER") withTouchAccent: Boolean = false,
  trailingCapsules: @Composable RowScope.() -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    StageActionButton(
      label = playLabel,
      onClick = onPlay,
      enabled = enabled,
      tone = StageButtonTone.Primary,
      leadingIconRes = playIconRes,
      fillWidth = true,
      minHeight = 44.dp,
      shape = SonanceStageTokens.shapes.sleeve,
      modifier = Modifier.weight(1.1f),
    )

    StageActionButton(
      label = stringResource(R.string.shuffle),
      onClick = onShuffle,
      enabled = enabled,
      tone = StageButtonTone.Secondary,
      leadingIconRes = R.drawable.shuffle,
      fillWidth = true,
      minHeight = 44.dp,
      shape = SonanceStageTokens.shapes.sleeveMirror,
      modifier = Modifier.weight(1f),
    )

    trailingCapsules()
  }
}

@Composable
internal fun PlaylistCapsuleButton(
  onClick: () -> Unit,
  borderColor: Color = SonanceStageTokens.colors.border,
  @Suppress("UNUSED_PARAMETER") withTouchAccent: Boolean = false,
  content: @Composable BoxScope.() -> Unit,
) {
  StageKeyButton(
    contentDescription = "Aksi playlist",
    onClick = onClick,
    size = 44.dp,
    shape = SonanceStageTokens.shapes.control,
  ) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center, content = content)
  }
}

@Composable
internal fun PlaylistDownloadCapsule(
  downloadState: Int,
  onClick: () -> Unit,
  showDownloadingSpinner: Boolean = false,
  withTouchAccent: Boolean = false,
  idleTint: Color = SonanceStageTokens.colors.inkPrimary,
) {
  val colors = SonanceStageTokens.colors
  PlaylistCapsuleButton(onClick = onClick, withTouchAccent = withTouchAccent) {
    when {
      showDownloadingSpinner && downloadState == Download.STATE_DOWNLOADING -> {
        CircularProgressIndicator(
          modifier = Modifier.size(18.dp),
          strokeWidth = 2.dp,
          color = colors.accent,
        )
      }
      downloadState == Download.STATE_COMPLETED -> {
        Icon(
          painter = painterResource(R.drawable.offline),
          contentDescription = stringResource(R.string.saved),
          modifier = Modifier.size(18.dp),
          tint = colors.success,
        )
      }
      else -> {
        Icon(
          painter = painterResource(R.drawable.download),
          contentDescription = stringResource(R.string.action_download),
          modifier = Modifier.size(18.dp),
          tint = idleTint,
        )
      }
    }
  }
}

@Composable
internal fun PlaylistSearchTextField(
  query: TextFieldValue,
  onQueryChange: (TextFieldValue) -> Unit,
  focusRequester: FocusRequester,
  @Suppress("UNUSED_PARAMETER") useThemedColors: Boolean = true,
) {
  val colors = SonanceStageTokens.colors
  StageInputField(
    value = query.text,
    onValueChange = { updated ->
      onQueryChange(TextFieldValue(text = updated, selection = androidx.compose.ui.text.TextRange(updated.length)))
    },
    placeholder = stringResource(R.string.search),
    singleLine = true,
    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
  )
}

@Composable
internal fun <T : Any> SongSearchAddDialog(
  playlistTitle: String,
  placeholderText: String,
  emptyQueryHint: String,
  onDismiss: () -> Unit,
  onSearch: suspend (String) -> List<T>,
  itemsContent: LazyListScope.(List<T>, onRemoveResult: (T) -> Unit) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var searchResults by remember { mutableStateOf<List<T>>(emptyList()) }
  var isSearching by remember { mutableStateOf(false) }

  LaunchedEffect(searchQuery) {
    if (searchQuery.length >= 2) {
      isSearching = true
      delay(350)
      searchResults = onSearch(searchQuery)
      isSearching = false
    } else {
      searchResults = emptyList()
      isSearching = false
    }
  }

  ListDialog(
    onDismiss = onDismiss,
    title = {
      Text(
        text = "Tambah Lagu ke $playlistTitle",
        style = SonanceStageTokens.type.stageTitle,
        color = colors.inkPrimary,
      )
    },
  ) {
    item {
      StageInputField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = placeholderText,
        singleLine = true,
        leadingIcon = {
          Icon(
            painter = painterResource(R.drawable.search),
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(18.dp),
          )
        },
        trailingIcon =
          if (searchQuery.isNotEmpty()) {
            {
              StageKeyButton(
                contentDescription = "Bersihkan",
                onClick = { searchQuery = "" },
                size = 28.dp,
                shape = SonanceStageTokens.shapes.tag,
              ) {
                Icon(
                  painter = painterResource(R.drawable.close),
                  contentDescription = null,
                  tint = colors.inkSecondary,
                  modifier = Modifier.size(14.dp),
                )
              }
            }
          } else null,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
      )
    }

    when {
      isSearching -> {
        item {
          Box(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            contentAlignment = Alignment.Center,
          ) {
            CircularProgressIndicator(
              modifier = Modifier.size(28.dp),
              strokeWidth = 2.dp,
              color = colors.accent,
            )
          }
        }
      }
      searchQuery.isNotBlank() && searchResults.isEmpty() -> {
        item {
          Text(
            text = stringResource(R.string.no_results_found),
            style = SonanceStageTokens.type.caption,
            color = colors.inkSecondary,
            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
            textAlign = TextAlign.Center,
          )
        }
      }
      searchQuery.isBlank() -> {
        item {
          Text(
            text = emptyQueryHint,
            style = SonanceStageTokens.type.caption,
            color = colors.inkMuted,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            textAlign = TextAlign.Center,
          )
        }
      }
    }

    itemsContent(searchResults) { removed ->
      searchResults = searchResults.filterNot { it === removed }
    }
  }
}

/** Shared scaffold for ranked stats playlists (My Top / My Bottom). */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun RankedStatsPlaylistScreen(
  navController: NavController,
  name: String,
  songs: List<Song>?,
  period: MyTopFilter,
  onPeriodChange: (MyTopFilter) -> Unit,
  @DrawableRes emptyIconRes: Int,
  @StringRes emptySubtitleRes: Int,
  emptyAccentColor: Color,
) {
  val context = LocalContext.current
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current
  val focusManager = LocalFocusManager.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val downloadUtil = LocalDownloadUtil.current
  val colors = SonanceStageTokens.colors

  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

  val totalDuration = remember(songs) { songs?.fastSumBy { it.song.duration } ?: 0 }

  var isSearching by remember { mutableStateOf(false) }
  var query by remember { mutableStateOf(TextFieldValue()) }
  val focusRequester = remember { FocusRequester() }
  LaunchedEffect(isSearching) {
    if (isSearching) focusRequester.requestFocus()
  }

  var inSelectMode by rememberSaveable { mutableStateOf(false) }
  val selection = rememberPlaylistSelection<String>()
  val onExitSelectionMode = {
    inSelectMode = false
    selection.clear()
  }

  val filteredSongs =
    remember(songs, query) {
      if (query.text.isEmpty()) songs.orEmpty()
      else
        songs
          ?.filter { song ->
            song.title.contains(query.text, ignoreCase = true) ||
              song.artists.any { it.name.contains(query.text, ignoreCase = true) }
          }
          .orEmpty()
    }

  LaunchedEffect(filteredSongs) {
    selection.fastForEachReversed { songId ->
      if (filteredSongs.none { it.id == songId }) selection.remove(songId)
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

  var downloadState by remember { mutableIntStateOf(Download.STATE_STOPPED) }
  LaunchedEffect(songs) {
    if (songs.isNullOrEmpty()) {
      downloadState = Download.STATE_STOPPED
      return@LaunchedEffect
    }
    downloadUtil.downloads.collect { downloads ->
      downloadState = DownloadUtil.computeDownloadState(songs.map { it.song.id }, downloads)
    }
  }

  var showRemoveDownloadDialog by remember { mutableStateOf(false) }
  if (showRemoveDownloadDialog) {
    RemoveDownloadPlaylistDialog(
      playlistName = name,
      onDismiss = { showRemoveDownloadDialog = false },
      onConfirm = {
        showRemoveDownloadDialog = false
        removePlaylistDownloads(context, songs.orEmpty().map { it.song.id })
      },
    )
  }

  val lazyListState = rememberLazyListState()

  Box(modifier = Modifier.fillMaxSize().background(colors.canvas)) {
    ThematicFullPageBackground(modifier = Modifier.fillMaxSize())
    LazyColumn(
      state = lazyListState,
      contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
    ) {
      if (songs != null) {
        if (songs.isEmpty()) {
          item(key = "empty_placeholder") {
            Box(
              modifier = Modifier.fillParentMaxSize().padding(bottom = 80.dp),
              contentAlignment = Alignment.Center,
            ) {
              LibraryEmptyCard(
                icon = emptyIconRes,
                title = name,
                subtitle = stringResource(emptySubtitleRes),
                accentColor = emptyAccentColor,
                modifier = Modifier.animateItem(),
              )
            }
          }
        } else {
          if (!isSearching) {
            item(key = "playlist_header") {
              val onToggleDownload = {
                syncPlaylistDownloads(
                  context = context,
                  downloads = downloadUtil.downloads.value,
                  songs = songs.map { it.id to it.title },
                  downloadState = downloadState,
                  onShowRemoveDialog = { showRemoveDownloadDialog = true },
                )
              }
              PlaylistSplitSleeveHeader(
                badgeText = "STATISTIK",
                title = name,
                subtitle =
                  buildString {
                    append(pluralStringResource(R.plurals.n_song, songs.size, songs.size))
                    if (totalDuration > 0) {
                      append(" • ")
                      append(makeTimeString(totalDuration * 1000L))
                    }
                  },
                modifier = Modifier.animateItem(),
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
                      painter = painterResource(R.drawable.queue_music),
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
                        ListQueue(title = name, items = songs.map { it.toMediaItem() })
                      )
                    },
                    onShuffle = {
                      playerConnection.playQueue(
                        ListQueue(title = name, items = songs.shuffled().map { it.toMediaItem() })
                      )
                    },
                  ) {
                    PlaylistDownloadCapsule(
                      downloadState = downloadState,
                      onClick = onToggleDownload,
                    )
                    PlaylistCapsuleButton(
                      onClick = {
                        menuState.show {
                          TopPlaylistMenu(
                            downloadState = downloadState,
                            onQueue = {
                              playerConnection.addToQueue(songs.map { it.toMediaItem() })
                            },
                            onDownload = onToggleDownload,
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
          }

          item(key = "songs_header") {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
            ) {
              SortHeader(
                sortType = period,
                sortDescending = false,
                onSortTypeChange = onPeriodChange,
                onSortDescendingChange = {},
                sortTypeText = ::topFilterLabelRes,
                modifier = Modifier.weight(1f),
                showDescending = false,
              )
            }
          }
        }
      }

      if (isSearching && filteredSongs.isEmpty()) {
        item(key = "no_results") {
          EmptyPlaceholder(
            icon = R.drawable.search,
            text = stringResource(R.string.no_results_found),
            modifier = Modifier.padding(top = 48.dp).animateItem(),
          )
        }
      }

      if (filteredSongs.isNotEmpty()) {
        itemsIndexed(items = filteredSongs, key = { index, song -> "${index}_${song.id}" }) { index, song ->
          val onCheckedChange: (Boolean) -> Unit = { checked ->
            if (checked) selection.add(song.id) else selection.remove(song.id)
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
                      song.song.id == mediaMetadata?.id -> playerConnection.togglePlayPause()
                      else -> {
                        val allSongs = songs.orEmpty()
                        playerConnection.playQueue(
                          ListQueue(
                            title = name,
                            items = allSongs.map { it.toMediaItem() },
                            startIndex =
                              allSongs.indexOfFirst { it.id == song.id }.coerceAtLeast(0),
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
      }

      item(key = "bottom_spacer") { Spacer(Modifier.height(35.dp)) }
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
          containerColor = colors.tray.copy(alpha = 0.92f),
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
            Text(text = name, style = SonanceStageTokens.type.stageTitle, color = colors.inkPrimary)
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
