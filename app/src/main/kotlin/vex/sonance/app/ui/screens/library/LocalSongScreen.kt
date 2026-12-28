package vex.sonance.app.ui.screens.library

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import java.text.Collator
import java.time.LocalDateTime
import java.util.Locale
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.CONTENT_TYPE_HEADER
import vex.sonance.app.constants.CONTENT_TYPE_SONG
import vex.sonance.app.constants.LocalSongsExcludedFoldersKey
import vex.sonance.app.constants.LocalSongsFolderFilterModeKey
import vex.sonance.app.constants.LocalSongsIncludedFoldersKey
import vex.sonance.app.constants.LocalSongsMinDurationSecondsKey
import vex.sonance.app.constants.LocalSongsSortDescendingKey
import vex.sonance.app.constants.LocalSongsSortTypeKey
import vex.sonance.app.db.entities.Song
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.extensions.togglePlayPause
import vex.sonance.app.localmedia.LocalFolderFilterMode
import vex.sonance.app.localmedia.LocalSongScanConfig
import vex.sonance.app.localmedia.SupportedLocalAudio
import vex.sonance.app.playback.queues.ListQueue
import vex.sonance.app.ui.component.LibrarySongListItem
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageInputField
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.StageLibraryKeycap
import vex.sonance.app.ui.component.rememberLibraryReducedMotion
import vex.sonance.app.ui.menu.SelectionSongMenu
import vex.sonance.app.ui.menu.SongMenu
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.utils.launchSafely
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.viewmodels.LocalSongsScanState
import vex.sonance.app.viewmodels.LocalSongsViewModel

/**
 * Displays locally scanned audio files with search, sorting, multi-select actions, and a scan
 * configuration sheet; supports both standalone navigation and embedded Library tab hosting.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalSongScreen(
  navController: NavController,
  onBack: () -> Unit = { navController.navigateUp() },
  isEmbedded: Boolean = false,
  filterContent: (@Composable () -> Unit)? = null,
  externalSearchQuery: String = "",
  viewModel: LocalSongsViewModel = hiltViewModel(),
) {
  val colors = SonanceStageTokens.colors
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val menuState = LocalMenuState.current
  val reducedMotion = rememberLibraryReducedMotion()
  val playerConnection = LocalPlayerConnection.current ?: return
  val isPlaying by playerConnection.isPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
  val songs by viewModel.songs.collectAsState()
  val scanState by viewModel.scanState.collectAsState()

  val listState = rememberLazyListState()
  val scanSheetState = rememberModalBottomSheetState()
  var showScanSheet by rememberSaveable { mutableStateOf(false) }
  var inSelectMode by rememberSaveable { mutableStateOf(false) }
  val selection = remember { mutableStateListOf<String>() }
  val onExitSelectionMode = {
    inSelectMode = false
    selection.clear()
  }
  var isSearchActive by rememberSaveable { mutableStateOf(false) }
  var query by rememberSaveable { mutableStateOf("") }

  val (sortDescending, onSortDescendingChange) =
    rememberPreference(LocalSongsSortDescendingKey, true)
  val (sortTypeName, onSortTypeNameChange) =
    rememberPreference(LocalSongsSortTypeKey, LocalSongSortType.MODIFIED.name)
  val (minimumDurationSeconds, onMinimumDurationSecondsChange) =
    rememberPreference(
      LocalSongsMinDurationSecondsKey,
      LocalSongScanConfig.DEFAULT_MINIMUM_DURATION_SECONDS,
    )
  val (filterModeName, onFilterModeNameChange) =
    rememberPreference(LocalSongsFolderFilterModeKey, LocalFolderFilterMode.EXCLUDE.name)
  val (excludedFolders, onExcludedFoldersChange) =
    rememberPreference(LocalSongsExcludedFoldersKey, LocalSongScanConfig.DEFAULT_EXCLUDED_FOLDERS)
  val (includedFolders, onIncludedFoldersChange) =
    rememberPreference(LocalSongsIncludedFoldersKey, emptySet())

  val filterMode =
    remember(filterModeName) {
      runCatching { LocalFolderFilterMode.valueOf(filterModeName) }
        .getOrDefault(LocalFolderFilterMode.EXCLUDE)
    }
  val sortType =
    remember(sortTypeName) {
      runCatching { LocalSongSortType.valueOf(sortTypeName) }
        .getOrDefault(LocalSongSortType.MODIFIED)
    }
  val scanConfig =
    remember(minimumDurationSeconds, excludedFolders, includedFolders, filterMode) {
      LocalSongScanConfig(
        minimumDurationSeconds = minimumDurationSeconds,
        excludedFolders = excludedFolders,
        includedFolders = includedFolders,
        filterMode = filterMode,
      )
    }

  val storagePermission = rememberStoragePermission()
  var hasStoragePermission by rememberStoragePermissionState(storagePermission)
  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasStoragePermission = granted
    }
  val excludedFolderPicker = rememberFolderPickerLauncher(excludedFolders, onExcludedFoldersChange)
  val includedFolderPicker = rememberFolderPickerLauncher(includedFolders, onIncludedFoldersChange)

  val collator = remember {
    Collator.getInstance(Locale.getDefault()).apply { strength = Collator.PRIMARY }
  }
  val effectiveQuery = externalSearchQuery.ifBlank { query }
  val visibleSongs by
    remember(songs, effectiveQuery, sortType, sortDescending, collator) {
      derivedStateOf {
        filterAndSortLocalSongs(
          songs = songs,
          query = effectiveQuery,
          sortType = sortType,
          sortDescending = sortDescending,
          collator = collator,
        )
      }
    }
  val queueItems = remember(visibleSongs) { visibleSongs.map { it.toMediaItem() } }

  val triggerScanOrPermission = {
    if (hasStoragePermission) {
      viewModel.scanDevice(scanConfig)
    } else {
      permissionLauncher.launch(storagePermission)
    }
  }

  val toggleSelectAll: () -> Unit = {
    if (selection.size == visibleSongs.size) {
      selection.clear()
    } else {
      selection.clear()
      selection.addAll(visibleSongs.map { it.id })
    }
  }

  val openSelectionMenu: () -> Unit = {
    menuState.show {
      SelectionSongMenu(
        songSelection = selection.mapNotNull { id -> songs.find { it.id == id } },
        onDismiss = menuState::dismiss,
        clearAction = onExitSelectionMode,
      )
    }
  }

  if (showScanSheet) {
    LocalSongScanSheet(
      hasStoragePermission = hasStoragePermission,
      scanState = scanState,
      minimumDurationSeconds = minimumDurationSeconds,
      onMinimumDurationSecondsChange = onMinimumDurationSecondsChange,
      filterMode = filterMode,
      onFilterModeChange = { onFilterModeNameChange(it.name) },
      excludedFolders = excludedFolders,
      onExcludedFoldersChange = onExcludedFoldersChange,
      onAddExcludedFolder = { excludedFolderPicker.launchSafely(null, context) },
      includedFolders = includedFolders,
      onIncludedFoldersChange = onIncludedFoldersChange,
      onAddIncludedFolder = { includedFolderPicker.launchSafely(null, context) },
      sheetState = scanSheetState,
      onDismiss = { showScanSheet = false },
      onPrimaryAction = triggerScanOrPermission,
    )
  }

  val bottomContentPadding =
    LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding() + 20.dp
  val contentPadding =
    if (isEmbedded) {
      LocalPlayerAwareWindowInsets.current.asPaddingValues()
    } else {
      PaddingValues(top = 8.dp, bottom = bottomContentPadding)
    }

  val renderMainList: @Composable (PaddingValues) -> Unit = { paddingValues ->
    LocalSongMainList(
      listState = listState,
      modifier = Modifier.fillMaxSize().padding(paddingValues),
      contentPadding = contentPadding,
      isEmbedded = isEmbedded,
      filterContent = filterContent,
      isSearchActive = isSearchActive,
      query = query,
      onQueryChange = { query = it },
      onCloseSearch = {
        query = ""
        isSearchActive = false
      },
      sortType = sortType,
      sortDescending = sortDescending,
      onSortTypeChange = { onSortTypeNameChange(it.name) },
      onSortDescendingChange = onSortDescendingChange,
      onOpenScanSheet = { showScanSheet = true },
      visibleSongs = visibleSongs,
      effectiveQuery = effectiveQuery,
      scanState = scanState,
      hasStoragePermission = hasStoragePermission,
      onTriggerScan = triggerScanOrPermission,
      inSelectMode = inSelectMode,
      selection = selection,
      activeSongId = mediaMetadata?.id,
      isPlaying = isPlaying,
      onToggleSongSelection = { songId, checked ->
        if (checked) {
          if (!selection.contains(songId)) selection.add(songId)
        } else {
          selection.remove(songId)
        }
      },
      onSongClick = { index, song ->
        when {
          inSelectMode -> {
            if (selection.contains(song.id)) selection.remove(song.id) else selection.add(song.id)
          }
          song.id == mediaMetadata?.id -> playerConnection.player.togglePlayPause()
          else ->
            playerConnection.playQueue(
              ListQueue(
                title =
                  context.getString(
                    if (effectiveQuery.isBlank()) R.string.local_history
                    else R.string.queue_searched_songs
                  ),
                items = queueItems,
                startIndex = index,
              )
            )
        }
      },
      onSongLongClick = { song ->
        if (!inSelectMode) {
          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
          inSelectMode = true
          if (!selection.contains(song.id)) selection.add(song.id)
        } else {
          menuState.show {
            SongMenu(
              originalSong = song,
              navController = navController,
              onDismiss = menuState::dismiss,
            )
          }
        }
      },
      onOpenSongMenu = { song ->
        menuState.show {
          SongMenu(
            originalSong = song,
            navController = navController,
            onDismiss = menuState::dismiss,
          )
        }
      },
    )
  }

  if (isEmbedded) {
    Box(modifier = Modifier.fillMaxSize()) {
      renderMainList(PaddingValues(0.dp))

      AnimatedVisibility(
        visible = inSelectMode,
        enter = if (reducedMotion) EnterTransition.None else fadeIn(),
        exit = if (reducedMotion) ExitTransition.None else fadeOut(),
        modifier = Modifier.align(Alignment.TopCenter),
      ) {
        LibrarySelectionTopBar(
          selectedCount = selection.size,
          allSelected = selection.size == visibleSongs.size && selection.isNotEmpty(),
          hasSelection = selection.isNotEmpty(),
          windowInsets = WindowInsets(0.dp),
          onExitSelectionMode = onExitSelectionMode,
          onToggleSelectAll = toggleSelectAll,
          onOpenSelectionMenu = openSelectionMenu,
        )
      }
    }
  } else {
    Scaffold(
      modifier = Modifier.fillMaxSize(),
      containerColor = colors.canvas,
      topBar = {
        LocalSongTopBar(
          inSelectMode = inSelectMode,
          isSearchActive = isSearchActive,
          selectedCount = selection.size,
          allSelected = selection.size == visibleSongs.size && selection.isNotEmpty(),
          hasSelection = selection.isNotEmpty(),
          query = query,
          reducedMotion = reducedMotion,
          onBack = onBack,
          onOpenSearch = { isSearchActive = true },
          onOpenScanSheet = { showScanSheet = true },
          onQueryChange = { query = it },
          onCloseSearch = {
            query = ""
            isSearchActive = false
          },
          onExitSelectionMode = onExitSelectionMode,
          onToggleSelectAll = toggleSelectAll,
          onOpenSelectionMenu = openSelectionMenu,
        )
      },
    ) { paddingValues ->
      Box(modifier = Modifier.fillMaxSize()) {
        ThematicFullPageBackground(modifier = Modifier.fillMaxSize())
        renderMainList(paddingValues)
      }
    }
  }
}

@Composable
private fun rememberStoragePermission(): String = remember {
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    Manifest.permission.READ_MEDIA_AUDIO
  } else {
    Manifest.permission.READ_EXTERNAL_STORAGE
  }
}

@Composable
private fun rememberStoragePermissionState(storagePermission: String) =
  LocalContext.current.let { context ->
    val lifecycleOwner = LocalLifecycleOwner.current
    val state =
      remember(storagePermission, context) {
        mutableStateOf(
          ContextCompat.checkSelfPermission(context, storagePermission) ==
            PackageManager.PERMISSION_GRANTED
        )
      }

    DisposableEffect(lifecycleOwner, storagePermission, context) {
      val observer = LifecycleEventObserver { _, event ->
        if (event == Lifecycle.Event.ON_RESUME) {
          state.value =
            ContextCompat.checkSelfPermission(context, storagePermission) ==
              PackageManager.PERMISSION_GRANTED
        }
      }
      lifecycleOwner.lifecycle.addObserver(observer)
      onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    state
  }

@Composable
private fun rememberFolderPickerLauncher(
  currentFolders: Set<String>,
  onFoldersChange: (Set<String>) -> Unit,
) =
  rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
    val normalizedFolder = uri?.toExcludedFolderEntry() ?: return@rememberLauncherForActivityResult
    onFoldersChange(LocalSongScanConfig.deduplicateFolderEntries(currentFolders + normalizedFolder))
  }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocalSongTopBar(
  inSelectMode: Boolean,
  isSearchActive: Boolean,
  selectedCount: Int,
  allSelected: Boolean,
  hasSelection: Boolean,
  query: String,
  reducedMotion: Boolean,
  onBack: () -> Unit,
  onOpenSearch: () -> Unit,
  onOpenScanSheet: () -> Unit,
  onQueryChange: (String) -> Unit,
  onCloseSearch: () -> Unit,
  onExitSelectionMode: () -> Unit,
  onToggleSelectAll: () -> Unit,
  onOpenSelectionMenu: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  AnimatedContent(
    targetState = inSelectMode to isSearchActive,
    transitionSpec = {
      if (reducedMotion) {
        EnterTransition.None togetherWith ExitTransition.None
      } else {
        fadeIn(SonanceStageTokens.motion.spec(150, false)) togetherWith
          fadeOut(SonanceStageTokens.motion.spec(120, false))
      }
    },
    label = "localSongTopBar",
  ) { (isSelecting, searching) ->
    when {
      isSelecting ->
        LibrarySelectionTopBar(
          selectedCount = selectedCount,
          allSelected = allSelected,
          hasSelection = hasSelection,
          windowInsets = TopAppBarDefaults.windowInsets,
          onExitSelectionMode = onExitSelectionMode,
          onToggleSelectAll = onToggleSelectAll,
          onOpenSelectionMenu = onOpenSelectionMenu,
        )
      searching ->
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .background(colors.dock)
              .statusBarsPadding()
        ) {
          LocalSongSearchField(
            query = query,
            onQueryChange = onQueryChange,
            onClose = onCloseSearch,
          )
          HorizontalDivider(thickness = 1.dp, color = colors.border.copy(alpha = 0.6f))
        }
      else ->
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .background(colors.dock)
              .statusBarsPadding()
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier =
              Modifier.fillMaxWidth()
                .padding(
                  horizontal = SonanceStageTokens.spacing.screenHorizontal,
                  vertical = 12.dp,
                ),
          ) {
            StageLibraryKeycap(
              iconRes = R.drawable.arrow_back,
              contentDescription = stringResource(R.string.back_button_desc),
              size = 38.dp,
              iconSize = 18.dp,
              onClick = onBack,
            )

            Text(
              text = stringResource(R.string.local_history),
              style = SonanceStageTokens.type.stageHeadline,
              color = colors.inkPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )

            StageLibraryKeycap(
              iconRes = R.drawable.search,
              contentDescription = stringResource(R.string.search),
              size = 38.dp,
              iconSize = 18.dp,
              onClick = onOpenSearch,
            )

            StageLibraryKeycap(
              iconRes = R.drawable.tune,
              contentDescription = stringResource(R.string.local_songs_scan_title),
              size = 38.dp,
              iconSize = 18.dp,
              onClick = onOpenScanSheet,
            )
          }
          HorizontalDivider(thickness = 1.dp, color = colors.border.copy(alpha = 0.6f))
        }
    }
  }
}

@Composable
private fun LocalSongSearchField(
  query: String,
  onQueryChange: (String) -> Unit,
  onClose: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .padding(
          horizontal = SonanceStageTokens.spacing.screenHorizontal,
          vertical = 10.dp,
        ),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    StageInputField(
      value = query,
      onValueChange = onQueryChange,
      placeholder = stringResource(R.string.search_library),
      modifier =
        Modifier.weight(1f).onPreviewKeyEvent { keyEvent ->
          if (keyEvent.type == KeyEventType.KeyUp && keyEvent.key == Key.Escape) {
            onClose()
            true
          } else {
            false
          }
        },
      leadingIcon = {
        Icon(
          painter = painterResource(R.drawable.search),
          contentDescription = null,
          tint = if (query.isNotEmpty()) colors.accent else colors.inkSecondary,
          modifier = Modifier.size(18.dp),
        )
      },
      trailingIcon =
        if (query.isNotEmpty()) {
          {
            StageKeyButton(
              contentDescription = stringResource(R.string.close),
              onClick = { onQueryChange("") },
              size = 28.dp,
              shape = CircleShape,
            ) {
              Icon(
                painter = painterResource(R.drawable.close),
                contentDescription = null,
                modifier = Modifier.size(14.dp),
              )
            }
          }
        } else {
          null
        },
    )

    StageLibraryKeycap(
      iconRes = R.drawable.arrow_back,
      contentDescription = stringResource(R.string.back_button_desc),
      size = 44.dp,
      iconSize = 18.dp,
      onClick = onClose,
    )
  }
}

@Composable
private fun LocalSongMainList(
  listState: LazyListState,
  modifier: Modifier,
  contentPadding: PaddingValues,
  isEmbedded: Boolean,
  filterContent: (@Composable () -> Unit)?,
  isSearchActive: Boolean,
  query: String,
  onQueryChange: (String) -> Unit,
  onCloseSearch: () -> Unit,
  sortType: LocalSongSortType,
  sortDescending: Boolean,
  onSortTypeChange: (LocalSongSortType) -> Unit,
  onSortDescendingChange: (Boolean) -> Unit,
  onOpenScanSheet: () -> Unit,
  visibleSongs: List<Song>,
  effectiveQuery: String,
  scanState: LocalSongsScanState,
  hasStoragePermission: Boolean,
  onTriggerScan: () -> Unit,
  inSelectMode: Boolean,
  selection: List<String>,
  activeSongId: String?,
  isPlaying: Boolean,
  onToggleSongSelection: (String, Boolean) -> Unit,
  onSongClick: (Int, Song) -> Unit,
  onSongLongClick: (Song) -> Unit,
  onOpenSongMenu: (Song) -> Unit,
) {
  LazyColumn(
    state = listState,
    modifier = modifier,
    contentPadding = contentPadding,
  ) {
    if (isEmbedded && filterContent != null) {
      item(key = "filter", contentType = CONTENT_TYPE_HEADER) { filterContent() }
    }

    if (isEmbedded && isSearchActive) {
      item(key = "embedded_search", contentType = CONTENT_TYPE_HEADER) {
        LocalSongSearchField(
          query = query,
          onQueryChange = onQueryChange,
          onClose = onCloseSearch,
        )
      }
    }

    item(key = "controls", contentType = CONTENT_TYPE_HEADER) {
      LocalSongControlsRow(
        sortType = sortType,
        sortDescending = sortDescending,
        visibleSongCount = visibleSongs.size,
        onSortTypeChange = onSortTypeChange,
        onSortDescendingChange = onSortDescendingChange,
        onScanClick = if (isEmbedded) onOpenScanSheet else null,
      )
    }

    if (visibleSongs.isEmpty()) {
      item(key = "empty", contentType = CONTENT_TYPE_HEADER) {
        LocalSongEmptyState(
          query = effectiveQuery,
          scanState = scanState,
          hasStoragePermission = hasStoragePermission,
          onScan = onTriggerScan,
          onConfigureFolders = onOpenScanSheet,
        )
      }
    } else {
      item(key = "local_songs_header", contentType = CONTENT_TYPE_HEADER) {
        LibrarySectionHeader(title = stringResource(R.string.filter_local))
      }

      itemsIndexed(
        items = visibleSongs,
        key = { _, item -> item.id },
        contentType = { _, _ -> CONTENT_TYPE_SONG },
      ) { index, song ->
        val isChecked = selection.contains(song.id)
        LibrarySongListItem(
          song = song,
          isActive = song.id == activeSongId,
          isPlaying = isPlaying,
          inSelectMode = inSelectMode,
          isSelected = isChecked,
          onSelectionChange = { checked -> onToggleSongSelection(song.id, checked) },
          showLikedIcon = false,
          showDownloadIcon = false,
          onClick = { onSongClick(index, song) },
          onLongClick = { onSongLongClick(song) },
          onOpenMenu = { onOpenSongMenu(song) },
          modifier = Modifier.animateItem(),
        )
      }
    }
  }
}

@Composable
private fun LocalSongControlsRow(
  sortType: LocalSongSortType,
  sortDescending: Boolean,
  visibleSongCount: Int,
  onSortTypeChange: (LocalSongSortType) -> Unit,
  onSortDescendingChange: (Boolean) -> Unit,
  onScanClick: (() -> Unit)? = null,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
  ) {
    LibrarySortHeaderBar(
      sortType = sortType,
      sortDescending = sortDescending,
      onSortTypeChange = onSortTypeChange,
      onSortDescendingChange = onSortDescendingChange,
      sortTypeText = { it.labelRes() },
      countText = pluralStringResource(R.plurals.n_song, visibleSongCount, visibleSongCount),
      modifier = Modifier.weight(1f),
    )

    onScanClick?.let { onClick ->
      Spacer(Modifier.width(10.dp))
      StageLibraryKeycap(
        iconRes = R.drawable.tune,
        contentDescription = stringResource(R.string.local_songs_scan_title),
        size = 36.dp,
        iconSize = 18.dp,
        onClick = onClick,
      )
    }
  }
}

@Composable
private fun LocalSongEmptyState(
  query: String,
  scanState: LocalSongsScanState,
  hasStoragePermission: Boolean,
  onScan: () -> Unit,
  onConfigureFolders: () -> Unit,
) {
  val colors = SonanceStageTokens.colors

  Row(
    modifier =
      Modifier.fillMaxWidth()
        .padding(
          horizontal = SonanceStageTokens.spacing.screenHorizontal,
          vertical = 18.dp,
        )
        .height(IntrinsicSize.Min)
        .clip(SonanceStageTokens.shapes.sleeve)
        .background(colors.sleeve)
        .border(1.dp, colors.border, SonanceStageTokens.shapes.sleeve),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(
      horizontalAlignment = Alignment.Start,
      modifier = Modifier.fillMaxWidth().padding(20.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(46.dp)
              .clip(CircleShape)
              .background(colors.tray)
              .border(1.dp, colors.border, CircleShape),
        ) {
          Icon(
            painter =
              painterResource(if (query.isNotBlank()) R.drawable.search else R.drawable.music_note),
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(22.dp),
          )
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text =
              stringResource(
                if (query.isBlank()) R.string.local_songs_empty_title
                else R.string.local_songs_no_matches_title
              ),
            style = SonanceStageTokens.type.sectionTitle,
            color = colors.inkPrimary,
          )
          Text(
            text =
              stringResource(
                if (query.isBlank()) R.string.local_songs_empty_desc
                else R.string.local_songs_no_matches_desc
              ),
            style = SonanceStageTokens.type.body,
            color = colors.inkSecondary,
          )
        }
      }

      if (query.isBlank()) {
        Spacer(modifier = Modifier.height(16.dp))

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
          val isUltraCompact = maxWidth < 310.dp
          val scanLabel =
            when {
              scanState.isScanning -> stringResource(R.string.scanning_device)
              !hasStoragePermission -> "Izinkan Akses Penyimpanan"
              else -> stringResource(R.string.scan_device)
            }
          val folderLabel = stringResource(R.string.local_songs_scan_filters_title)

          if (isUltraCompact) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              StageActionButton(
                label = scanLabel,
                onClick = onScan,
                tone = StageButtonTone.Primary,
                isLoading = scanState.isScanning,
                enabled = !scanState.isScanning,
                leadingIconRes = if (scanState.isScanning) R.drawable.sync else R.drawable.search,
                fillWidth = true,
              )
              StageActionButton(
                label = folderLabel,
                onClick = onConfigureFolders,
                tone = StageButtonTone.Secondary,
                leadingIconRes = R.drawable.tune,
                fillWidth = true,
              )
            }
          } else {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              StageActionButton(
                label = scanLabel,
                onClick = onScan,
                tone = StageButtonTone.Primary,
                isLoading = scanState.isScanning,
                enabled = !scanState.isScanning,
                leadingIconRes = if (scanState.isScanning) R.drawable.sync else R.drawable.search,
                modifier = Modifier.weight(1.25f),
              )
              StageActionButton(
                label = folderLabel,
                onClick = onConfigureFolders,
                tone = StageButtonTone.Secondary,
                leadingIconRes = R.drawable.tune,
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      }
    }
  }
}

private fun filterAndSortLocalSongs(
  songs: List<Song>,
  query: String,
  sortType: LocalSongSortType,
  sortDescending: Boolean,
  collator: Collator,
): List<Song> {
  val normalizedQuery = query.trim()
  val supportedSongs = songs.filter { song ->
    song.format == null || SupportedLocalAudio.isSupportedMimeType(song.format?.mimeType)
  }
  val filtered =
    if (normalizedQuery.isBlank()) {
      supportedSongs
    } else {
      supportedSongs.filter { song ->
        song.song.title.contains(normalizedQuery, ignoreCase = true) ||
          song.song.albumName.orEmpty().contains(normalizedQuery, ignoreCase = true) ||
          song.artists.any { artist -> artist.name.contains(normalizedQuery, ignoreCase = true) }
      }
    }

  val sorted =
    when (sortType) {
      LocalSongSortType.MODIFIED ->
        filtered.sortedBy { song -> song.song.dateModified ?: LocalDateTime.MIN }
      LocalSongSortType.NAME -> filtered.sortedWith(compareBy(collator) { song -> song.song.title })
      LocalSongSortType.ARTIST ->
        filtered.sortedWith(
          compareBy(collator) { song ->
            song.artists.joinToString(separator = "") { artist -> artist.name }
          }
        )
      LocalSongSortType.ALBUM ->
        filtered.sortedWith(compareBy(collator) { song -> song.song.albumName.orEmpty() })
    }

  return if (sortDescending) sorted.asReversed() else sorted
}

private fun Uri.toExcludedFolderEntry(): String? {
  if (!DocumentsContract.isTreeUri(this)) return null
  val treeDocumentId = runCatching {
    DocumentsContract.getTreeDocumentId(this)
  }
    .getOrNull()
    .orEmpty()
  val relativeFolder = treeDocumentId.substringAfter(':', missingDelimiterValue = treeDocumentId)
  return LocalSongScanConfig.normalizeFolderEntry(relativeFolder).takeIf(String::isNotEmpty)
}

private enum class LocalSongSortType {
  MODIFIED,
  NAME,
  ARTIST,
  ALBUM,
}

private fun LocalSongSortType.labelRes(): Int =
  when (this) {
    LocalSongSortType.MODIFIED -> R.string.sort_by_last_updated
    LocalSongSortType.NAME -> R.string.sort_by_name
    LocalSongSortType.ARTIST -> R.string.sort_by_artist
    LocalSongSortType.ALBUM -> R.string.sort_by_album
  }
