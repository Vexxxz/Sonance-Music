package vex.sonance.app.ui.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachReversed
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import java.time.format.DateTimeFormatter
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.HistorySource
import vex.sonance.app.constants.InnerTubeCookieKey
import vex.sonance.app.db.entities.EventWithSong
import vex.sonance.app.extensions.metadata
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.playback.queues.ListQueue
import vex.sonance.app.playback.queues.YouTubeQueue
import vex.sonance.app.ui.component.HideOnScrollFAB
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.MenuState
import vex.sonance.app.ui.component.SongListItem
import vex.sonance.app.ui.component.StageInputField
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.StageSegmentedTabs
import vex.sonance.app.ui.component.StageTopHeader
import vex.sonance.app.ui.component.YouTubeListItem
import vex.sonance.app.ui.menu.SelectionMediaMetadataMenu
import vex.sonance.app.ui.menu.SongMenu
import vex.sonance.app.ui.menu.YouTubeSongMenu
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.utils.listItemShape
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.viewmodels.DateAgo
import vex.sonance.app.viewmodels.HistoryViewModel
import vex.sonance.innertube.pages.HistoryPage
import vex.sonance.innertube.utils.hasSupportedYouTubeAuthCookie

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HistoryScreen(
  navController: NavController,
  viewModel: HistoryViewModel = hiltViewModel(),
) {
  val colors = SonanceStageTokens.colors
  val context = LocalContext.current
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

  var inSelectMode by rememberSaveable { mutableStateOf(false) }
  val selection =
    rememberSaveable(
      saver =
        listSaver<MutableList<Long>, Long>(
          save = { it.toList() },
          restore = { it.toMutableStateList() },
        )
    ) {
      mutableStateListOf()
    }
  val exitSelectionMode = {
    inSelectMode = false
    selection.clear()
  }

  var isSearching by rememberSaveable { mutableStateOf(false) }
  var query by
    rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
  val focusRequester = remember { FocusRequester() }
  LaunchedEffect(isSearching) {
    if (isSearching) focusRequester.requestFocus()
  }
  if (isSearching) {
    BackHandler {
      isSearching = false
      query = TextFieldValue()
    }
  } else if (inSelectMode) {
    BackHandler(onBack = exitSelectionMode)
  }

  val historySource by viewModel.historySource.collectAsState()
  val historyPage by viewModel.historyPage.collectAsState()
  val events by viewModel.events.collectAsState()
  val innerTubeCookie by rememberPreference(InnerTubeCookieKey, "")
  val isLoggedIn = remember(innerTubeCookie) { hasSupportedYouTubeAuthCookie(innerTubeCookie) }

  val filteredEvents = remember(events, query) { filterLocalHistory(events, query.text) }
  val filteredRemoteSections =
    remember(historyPage, query) { filterRemoteHistory(historyPage, query.text) }
  val allEvents = remember(filteredEvents) { filteredEvents.values.flatten() }

  LaunchedEffect(allEvents) {
    selection.fastForEachReversed { eventId ->
      if (allEvents.none { it.event.id == eventId }) {
        selection.remove(eventId)
      }
    }
  }

  val lazyListState = rememberLazyListState()
  val topPad =
    WindowInsets.systemBars.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding()
  val bottomPad =
    LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding()

  Scaffold(
    containerColor = colors.canvas,
    topBar = {
      Column(
        modifier = Modifier.fillMaxWidth().padding(top = topPad + 8.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        StageTopHeader(
          kicker = if (inSelectMode) "PILIH ITEM" else "RIWAYAT PUTAR",
          title =
            if (inSelectMode) pluralStringResource(R.plurals.n_selected, selection.size, selection.size)
            else stringResource(R.string.history),
          onBack = {
            when {
              inSelectMode -> exitSelectionMode()
              isSearching -> {
                isSearching = false
                query = TextFieldValue()
              }
              else -> navController.navigateUp()
            }
          },
          actions = {
            if (inSelectMode) {
              Checkbox(
                checked = selection.size == allEvents.size && selection.isNotEmpty(),
                onCheckedChange = {
                  if (selection.size == allEvents.size) {
                    selection.clear()
                  } else {
                    selection.clear()
                    selection.addAll(allEvents.map { it.event.id })
                  }
                },
                colors =
                  CheckboxDefaults.colors(
                    checkedColor = colors.accent,
                    checkmarkColor = colors.onAccent,
                  ),
              )
              StageKeyButton(
                contentDescription = "Aksi pilihan",
                enabled = selection.isNotEmpty(),
                disabledReason = if (selection.isEmpty()) "Pilih lagu" else null,
                onClick = {
                  menuState.show {
                    SelectionMediaMetadataMenu(
                      songSelection =
                        selection.mapNotNull { eventId ->
                          allEvents.find { it.event.id == eventId }?.song?.toMediaItem()?.metadata
                        },
                      onDismiss = menuState::dismiss,
                      clearAction = exitSelectionMode,
                      currentItems = emptyList(),
                    )
                  }
                },
                size = 40.dp,
                shape = CircleShape,
              ) {
                Icon(
                  painter = painterResource(R.drawable.more_vert),
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
              }
            } else if (!isSearching) {
              StageKeyButton(
                contentDescription = stringResource(R.string.search),
                onClick = { isSearching = true },
                size = 40.dp,
                shape = CircleShape,
              ) {
                Icon(
                  painter = painterResource(R.drawable.search),
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          },
        )

        if (isSearching && !inSelectMode) {
          StageInputField(
            value = query.text,
            onValueChange = { query = TextFieldValue(it) },
            placeholder = stringResource(R.string.search),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            trailingIcon =
              if (query.text.isNotEmpty()) {
                {
                  StageKeyButton(
                    contentDescription = "Clear",
                    onClick = { query = TextFieldValue() },
                    size = 30.dp,
                    shape = SonanceStageTokens.shapes.tag,
                  ) {
                    Icon(
                      painter = painterResource(R.drawable.close),
                      contentDescription = null,
                      modifier = Modifier.size(14.dp),
                    )
                  }
                }
              } else null,
            modifier =
              Modifier
                .fillMaxWidth()
                .padding(horizontal = SonanceStageTokens.spacing.screenHorizontal)
                .focusRequester(focusRequester),
          )
        }
      }
    },
  ) { paddingValues ->
    Box(Modifier.fillMaxSize().padding(paddingValues)) {
      ThematicFullPageBackground(modifier = Modifier.fillMaxSize())

      LazyColumn(
        state = lazyListState,
        contentPadding =
          PaddingValues(
            start = SonanceStageTokens.spacing.screenHorizontal,
            end = SonanceStageTokens.spacing.screenHorizontal,
            top = 6.dp,
            bottom = bottomPad + 96.dp,
          ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier =
          Modifier
            .fillMaxSize()
            .semantics { liveRegion = LiveRegionMode.Polite },
      ) {
        if (isLoggedIn) {
          item(key = "source_tabs", contentType = "source_selector") {
            StageSegmentedTabs(
              items = listOf(HistorySource.LOCAL, HistorySource.REMOTE),
              selectedItem = historySource,
              onSelect = { source ->
                viewModel.historySource.value = source
                if (source == HistorySource.REMOTE) {
                  viewModel.fetchRemoteHistory()
                }
              },
              labelProvider = {
                if (it == HistorySource.LOCAL) context.getString(R.string.local_history)
                else context.getString(R.string.remote_history)
              },
              modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            )
          }
        }

        if (historySource == HistorySource.REMOTE && isLoggedIn) {
          remoteHistorySection(
            sections = filteredRemoteSections,
            mediaMetadata = mediaMetadata,
            isPlaying = isPlaying,
            playerConnection = playerConnection,
            menuState = menuState,
            navController = navController,
            onRefreshHistory = viewModel::fetchRemoteHistory,
          )
        } else {
          localHistorySection(
            context = context,
            filteredEvents = filteredEvents,
            mediaMetadata = mediaMetadata,
            isPlaying = isPlaying,
            inSelectMode = inSelectMode,
            selection = selection,
            playerConnection = playerConnection,
            menuState = menuState,
            haptic = haptic,
            navController = navController,
            onEnterSelectMode = { eventId ->
              inSelectMode = true
              selection.add(eventId)
            },
          )
        }

        item(key = "bottom_spacer_history") {
          Spacer(modifier = Modifier.height(16.dp).animateItem())
        }
      }

      HideOnScrollFAB(
        visible =
          if (historySource == HistorySource.REMOTE) {
            filteredRemoteSections?.any { it.songs.isNotEmpty() } == true
          } else {
            allEvents.isNotEmpty()
          },
        lazyListState = lazyListState,
        icon = R.drawable.shuffle,
        onClick = {
          val shuffledItems =
            if (historySource == HistorySource.REMOTE && historyPage != null) {
              filteredRemoteSections
                ?.flatMap { it.songs }
                .orEmpty()
                .map { it.toMediaItem() }
                .shuffled()
            } else {
              allEvents.map { it.song.toMediaItem() }.shuffled()
            }
          if (shuffledItems.isNotEmpty()) {
            playerConnection.playQueue(
              ListQueue(title = context.getString(R.string.history), items = shuffledItems)
            )
          }
        },
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
private fun LazyListScope.remoteHistorySection(
  sections: List<HistoryPage.HistorySection>?,
  mediaMetadata: MediaMetadata?,
  isPlaying: Boolean,
  playerConnection: PlayerConnection,
  menuState: MenuState,
  navController: NavController,
  onRefreshHistory: () -> Unit,
) {
  sections?.forEach { section ->
    stickyHeader {
      val colors = SonanceStageTokens.colors
      Surface(color = colors.canvas.copy(alpha = 0.92f), modifier = Modifier.fillMaxWidth()) {
        Text(
          text = section.title.uppercase(),
          style = SonanceStageTokens.type.microTag,
          color = colors.accent,
          modifier = Modifier.padding(vertical = 8.dp),
        )
      }
    }

    itemsIndexed(
      items = section.songs,
      key = { index, song -> "${section.title}_${song.id}_$index" },
      contentType = { _, _ -> "remote_history_song" },
    ) { index, song ->
      val colors = SonanceStageTokens.colors
      val openSongMenu = {
        menuState.show {
          YouTubeSongMenu(
            song = song,
            navController = navController,
            onDismiss = menuState::dismiss,
            onHistoryRemoved = onRefreshHistory,
          )
        }
      }

      val shape = listItemShape(index, section.songs.size)
      YouTubeListItem(
        item = song,
        isActive = song.id == mediaMetadata?.id,
        isPlaying = isPlaying,
        shape = shape,
        trailingContent = {
          StageKeyButton(
            contentDescription = "Opsi",
            onClick = openSongMenu,
            size = 36.dp,
            shape = SonanceStageTokens.shapes.tag,
          ) {
            Icon(
              painter = painterResource(R.drawable.more_vert),
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
          }
        },
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.sleeve)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
              onClick = {
                if (song.id == mediaMetadata?.id) {
                  playerConnection.togglePlayPause()
                } else {
                  playerConnection.playQueue(YouTubeQueue.radio(song.toMediaMetadata()))
                }
              },
              onLongClick = openSongMenu,
            )
            .animateItem(),
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
private fun LazyListScope.localHistorySection(
  context: Context,
  filteredEvents: Map<DateAgo, List<EventWithSong>>,
  mediaMetadata: MediaMetadata?,
  isPlaying: Boolean,
  inSelectMode: Boolean,
  selection: MutableList<Long>,
  playerConnection: PlayerConnection,
  menuState: MenuState,
  haptic: HapticFeedback,
  navController: NavController,
  onEnterSelectMode: (Long) -> Unit,
) {
  filteredEvents.forEach { (dateAgo, dateEvents) ->
    val sectionTitle = dateAgo.toDisplayLabel(context)
    stickyHeader {
      val colors = SonanceStageTokens.colors
      Surface(color = colors.canvas.copy(alpha = 0.92f), modifier = Modifier.fillMaxWidth()) {
        Text(
          text = sectionTitle.uppercase(),
          style = SonanceStageTokens.type.microTag,
          color = colors.accent,
          modifier = Modifier.padding(vertical = 8.dp),
        )
      }
    }

    itemsIndexed(
      items = dateEvents,
      key = { index, event -> "${dateAgo}_${event.event.id}_$index" },
      contentType = { _, _ -> "local_history_song" },
    ) { index, event ->
      val colors = SonanceStageTokens.colors
      val onCheckedChange: (Boolean) -> Unit = { checked ->
        if (checked) selection.add(event.event.id) else selection.remove(event.event.id)
      }

      val shape = listItemShape(index, dateEvents.size)
      SongListItem(
        song = event.song,
        isActive = event.song.id == mediaMetadata?.id,
        isPlaying = isPlaying,
        showInLibraryIcon = true,
        shape = shape,
        trailingContent = {
          if (inSelectMode) {
            Checkbox(
              checked = event.event.id in selection,
              onCheckedChange = onCheckedChange,
              colors =
                CheckboxDefaults.colors(
                  checkedColor = colors.accent,
                  checkmarkColor = colors.onAccent,
                ),
            )
          } else {
            StageKeyButton(
              contentDescription = "Opsi",
              onClick = {
                menuState.show {
                  SongMenu(
                    originalSong = event.song,
                    event = event.event,
                    navController = navController,
                    onDismiss = menuState::dismiss,
                  )
                }
              },
              size = 36.dp,
              shape = SonanceStageTokens.shapes.tag,
            ) {
              Icon(
                painter = painterResource(R.drawable.more_vert),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            }
          }
        },
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (event.event.id in selection) colors.accent.copy(alpha = 0.14f) else colors.sleeve)
            .border(
              1.dp,
              if (event.event.id in selection) colors.accent else colors.border,
              shape,
            )
            .combinedClickable(
              onClick = {
                when {
                  inSelectMode -> onCheckedChange(event.event.id !in selection)
                  event.song.id == mediaMetadata?.id -> playerConnection.togglePlayPause()
                  else ->
                    playerConnection.playQueue(
                      ListQueue(
                        title = sectionTitle,
                        items = dateEvents.map { it.song.toMediaItem() },
                        startIndex = index,
                      )
                    )
                }
              },
              onLongClick = {
                if (!inSelectMode) {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  onEnterSelectMode(event.event.id)
                }
              },
            )
            .animateItem(),
      )
    }
  }
}

private fun DateAgo.toDisplayLabel(context: Context): String =
  when (this) {
    DateAgo.Today -> context.getString(R.string.today)
    DateAgo.Yesterday -> context.getString(R.string.yesterday)
    DateAgo.ThisWeek -> context.getString(R.string.this_week)
    DateAgo.LastWeek -> context.getString(R.string.last_week)
    is DateAgo.Other -> date.format(DateTimeFormatter.ofPattern("yyyy/MM"))
  }

private fun filterLocalHistory(
  events: Map<DateAgo, List<EventWithSong>>,
  queryText: String,
): Map<DateAgo, List<EventWithSong>> {
  if (queryText.isEmpty()) return events
  return events
    .mapValues { (_, songs) ->
      songs.filter { event ->
        event.song.song.title.contains(queryText, ignoreCase = true) ||
          event.song.artists.any { it.name.contains(queryText, ignoreCase = true) }
      }
    }
    .filterValues { it.isNotEmpty() }
}

private fun filterRemoteHistory(
  historyPage: HistoryPage?,
  queryText: String,
): List<HistoryPage.HistorySection>? {
  val sections = historyPage?.sections ?: return null
  if (queryText.isEmpty()) return sections
  return sections
    .map { section ->
      section.copy(
        songs =
          section.songs.filter { song ->
            song.title.contains(queryText, ignoreCase = true) ||
              song.artists.any { it.name.contains(queryText, ignoreCase = true) }
          }
      )
    }
    .filter { it.songs.isNotEmpty() }
}
