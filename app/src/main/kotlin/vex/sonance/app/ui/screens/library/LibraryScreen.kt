package vex.sonance.app.ui.screens.library

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.R
import vex.sonance.app.constants.ChipSortTypeKey
import vex.sonance.app.constants.LibraryFilter
import vex.sonance.app.ui.component.CreatePlaylistDialog
import vex.sonance.app.ui.component.StageInputField
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.StageLibraryKeycap
import vex.sonance.app.ui.component.StageSurfaceRow
import vex.sonance.app.ui.component.TextFieldDialog
import vex.sonance.app.ui.component.rememberLibraryReducedMotion
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.utils.onlinePlaylistIdFromUrl
import vex.sonance.app.utils.onlinePlaylistRoute
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.viewmodels.LibraryMixViewModel

/**
 * Root Library destination on the Listening Stage system: theme-reactive backdrop, tactile filter
 * strip, expandable search capsule, pull-to-refresh sync, and playlist creation/import sheets.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(navController: NavController) {
  val colors = SonanceStageTokens.colors
  var filterType by rememberEnumPreference(ChipSortTypeKey, LibraryFilter.LIBRARY)
  val mixViewModel: LibraryMixViewModel = hiltViewModel()
  val isRefreshing by mixViewModel.isRefreshing.collectAsState()
  val pullRefreshState = rememberPullToRefreshState()

  var showFabMenu by remember { mutableStateOf(false) }
  var showImportMenu by remember { mutableStateOf(false) }
  var showYoutubeImportDialog by remember { mutableStateOf(false) }
  var showCreatePlaylistDialog by rememberSaveable { mutableStateOf(false) }
  var isSearchExpanded by rememberSaveable { mutableStateOf(false) }
  var searchQuery by rememberSaveable { mutableStateOf("") }

  BackHandler(enabled = isSearchExpanded) {
    isSearchExpanded = false
    searchQuery = ""
  }
  BackHandler(enabled = !isSearchExpanded && filterType != LibraryFilter.LIBRARY) {
    filterType = LibraryFilter.LIBRARY
  }

  LibraryResetNavigationEffect(
    navController = navController,
    onReset = {
      if (filterType != LibraryFilter.LIBRARY) {
        filterType = LibraryFilter.LIBRARY
      }
      if (isSearchExpanded || searchQuery.isNotEmpty()) {
        isSearchExpanded = false
        searchQuery = ""
      }
    },
  )

  val libraryInsets = rememberLibraryWindowInsets()
  val filterOptions = rememberLibraryFilterOptions()

  val filterContent: @Composable () -> Unit = {
    LibraryFilterHeader(
      isSearchExpanded = isSearchExpanded,
      searchQuery = searchQuery,
      onSearchQueryChange = { searchQuery = it },
      onExpandSearch = { isSearchExpanded = true },
      onCloseSearch = {
        isSearchExpanded = false
        searchQuery = ""
      },
      onOpenAddMenu = { showFabMenu = true },
      filterOptions = filterOptions,
      selectedFilter = filterType,
      onSelectFilter = { filterType = it },
    )
  }

  CompositionLocalProvider(LocalPlayerAwareWindowInsets provides libraryInsets) {
    Box(modifier = Modifier.fillMaxSize().background(colors.canvas)) {
      ThematicFullPageBackground(modifier = Modifier.fillMaxSize())

      PullToRefreshBox(
        state = pullRefreshState,
        isRefreshing = isRefreshing,
        onRefresh = mixViewModel::refresh,
        indicator = {
          PullToRefreshDefaults.Indicator(
            state = pullRefreshState,
            isRefreshing = isRefreshing,
            containerColor = colors.elevated,
            color = colors.accent,
            modifier = Modifier.align(Alignment.TopCenter),
          )
        },
        modifier = Modifier.fillMaxSize(),
      ) {
        LibraryCategoryContent(
          filterType = filterType,
          navController = navController,
          filterContent = filterContent,
          searchQuery = searchQuery,
          onResetFilter = { filterType = LibraryFilter.LIBRARY },
        )
      }
    }
  }

  if (showFabMenu) {
    LibraryActionBottomSheet(
      onDismiss = { showFabMenu = false },
      onCreatePlaylist = {
        showFabMenu = false
        showCreatePlaylistDialog = true
      },
      onImportPlaylist = {
        showFabMenu = false
        showImportMenu = true
      },
    )
  }

  if (showImportMenu) {
    LibraryImportBottomSheet(
      onDismiss = { showImportMenu = false },
      onImportSpotify = {
        showImportMenu = false
        navController.navigate("settings/spotify_import")
      },
      onImportYoutubeMusic = {
        showImportMenu = false
        showYoutubeImportDialog = true
      },
    )
  }

  if (showYoutubeImportDialog) {
    LibraryYoutubeImportDialog(
      navController = navController,
      onDismiss = { showYoutubeImportDialog = false },
    )
  }

  if (showCreatePlaylistDialog) {
    CreatePlaylistDialog(
      onDismiss = { showCreatePlaylistDialog = false },
      initialTextFieldValue = null,
      allowSyncing = true,
      onPlaylistCreated = { playlistId ->
        showCreatePlaylistDialog = false
        navController.navigate("local_playlist/$playlistId")
      },
    )
  }
}

@Composable
private fun LibraryResetNavigationEffect(
  navController: NavController,
  onReset: () -> Unit,
) {
  val backStackEntry by navController.currentBackStackEntryAsState()
  val resetToInitial =
    backStackEntry?.savedStateHandle?.getStateFlow("resetToInitial", false)?.collectAsState()
  val scrollToTop =
    backStackEntry?.savedStateHandle?.getStateFlow("scrollToTop", false)?.collectAsState()

  LaunchedEffect(resetToInitial?.value, scrollToTop?.value) {
    if (resetToInitial?.value != true && scrollToTop?.value != true) return@LaunchedEffect
    if (resetToInitial?.value == true) {
      onReset()
    }
    backStackEntry?.savedStateHandle?.set("resetToInitial", false)
    backStackEntry?.savedStateHandle?.set("scrollToTop", false)
  }
}

@Composable
private fun rememberLibraryWindowInsets(): WindowInsets {
  val currentInsets = LocalPlayerAwareWindowInsets.current
  val density = LocalDensity.current
  val layoutDirection = LocalLayoutDirection.current
  val statusBarTop = WindowInsets.systemBars.getTop(density)

  return remember(currentInsets, density, layoutDirection, statusBarTop) {
    object : WindowInsets {
      override fun getLeft(density: Density, layoutDirection: LayoutDirection) =
        currentInsets.getLeft(density, layoutDirection)

      override fun getTop(density: Density) = statusBarTop

      override fun getRight(density: Density, layoutDirection: LayoutDirection) =
        currentInsets.getRight(density, layoutDirection)

      override fun getBottom(density: Density) = currentInsets.getBottom(density)
    }
  }
}

@Composable
private fun rememberLibraryFilterOptions(): List<Pair<LibraryFilter, String>> =
  listOf(
    LibraryFilter.LIBRARY to stringResource(R.string.filter_all),
    LibraryFilter.PLAYLISTS to stringResource(R.string.filter_playlists),
    LibraryFilter.SONGS to stringResource(R.string.filter_songs),
    LibraryFilter.ALBUMS to stringResource(R.string.filter_albums),
    LibraryFilter.ARTISTS to stringResource(R.string.filter_artists),
    LibraryFilter.LOCAL to stringResource(R.string.filter_local),
    LibraryFilter.SPOTIFY to stringResource(R.string.filter_spotify),
  )

@Composable
private fun LibraryFilterHeader(
  isSearchExpanded: Boolean,
  searchQuery: String,
  onSearchQueryChange: (String) -> Unit,
  onExpandSearch: () -> Unit,
  onCloseSearch: () -> Unit,
  onOpenAddMenu: () -> Unit,
  filterOptions: List<Pair<LibraryFilter, String>>,
  selectedFilter: LibraryFilter,
  onSelectFilter: (LibraryFilter) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberLibraryReducedMotion()
  Column(
    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
  ) {
    AnimatedContent(
      targetState = isSearchExpanded,
      transitionSpec = {
        if (reducedMotion) {
          EnterTransition.None togetherWith ExitTransition.None
        } else {
          (slideInVertically(SonanceStageTokens.motion.springSnappy(false)) { -it / 4 } +
            fadeIn(tween(180))) togetherWith
            (slideOutVertically(tween(140)) { -it / 4 } + fadeOut(tween(130)))
        }
      },
      label = "librarySearchHeaderSwap",
    ) { expanded ->
      if (expanded) {
        LibrarySearchBarRow(
          searchQuery = searchQuery,
          onSearchQueryChange = onSearchQueryChange,
          onCloseSearch = onCloseSearch,
        )
      } else {
        LibraryTopActionRow(
          onExpandSearch = onExpandSearch,
          onOpenAddMenu = onOpenAddMenu,
        )
      }
    }

    HorizontalDivider(thickness = 1.dp, color = colors.border.copy(alpha = 0.6f))

    LibraryFilterSegmentStrip(
      options = filterOptions,
      selectedFilter = selectedFilter,
      onSelectFilter = onSelectFilter,
    )
  }
}

@Composable
private fun LibrarySearchBarRow(
  searchQuery: String,
  onSearchQueryChange: (String) -> Unit,
  onCloseSearch: () -> Unit,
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
      value = searchQuery,
      onValueChange = onSearchQueryChange,
      placeholder = stringResource(R.string.search_library_hint),
      modifier =
        Modifier.weight(1f).onPreviewKeyEvent { keyEvent ->
          if (keyEvent.type == KeyEventType.KeyUp && keyEvent.key == Key.Escape) {
            onCloseSearch()
            true
          } else {
            false
          }
        },
      leadingIcon = {
        Icon(
          painter = painterResource(R.drawable.search),
          contentDescription = null,
          tint = if (searchQuery.isNotEmpty()) colors.accent else colors.inkSecondary,
          modifier = Modifier.size(18.dp),
        )
      },
      trailingIcon =
        if (searchQuery.isNotEmpty()) {
          {
            StageKeyButton(
              contentDescription = "Bersihkan pencarian",
              onClick = { onSearchQueryChange("") },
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
      iconRes = R.drawable.close,
      contentDescription = stringResource(R.string.close),
      size = 44.dp,
      iconSize = 18.dp,
      onClick = onCloseSearch,
    )
  }
}

@Composable
private fun LibraryTopActionRow(
  onExpandSearch: () -> Unit,
  onOpenAddMenu: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  BoxWithConstraints(
    modifier =
      Modifier.fillMaxWidth()
        .padding(
          horizontal = SonanceStageTokens.spacing.screenHorizontal,
          vertical = 12.dp,
        )
  ) {
    val isUltraCompact = maxWidth < 330.dp
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(
        modifier = Modifier.weight(1f).padding(end = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = "KOLEKSI PRIBADI",
          style = SonanceStageTokens.type.microTag,
          color = colors.accent,
        )
        Text(
          text = stringResource(R.string.filter_library),
          style =
            if (isUltraCompact) {
              SonanceStageTokens.type.stageHeadline
            } else {
              SonanceStageTokens.type.stageDisplay
            },
          color = colors.inkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        StageLibraryKeycap(
          iconRes = R.drawable.search,
          contentDescription = stringResource(R.string.search),
          size = 40.dp,
          iconSize = 18.dp,
          onClick = onExpandSearch,
        )
        StageLibraryKeycap(
          iconRes = R.drawable.add,
          contentDescription = stringResource(R.string.create_playlist),
          size = 40.dp,
          iconSize = 19.dp,
          isPrimaryAccent = true,
          onClick = onOpenAddMenu,
        )
      }
    }
  }
}

@Composable
private fun LibraryFilterSegmentStrip(
  options: List<Pair<LibraryFilter, String>>,
  selectedFilter: LibraryFilter,
  onSelectFilter: (LibraryFilter) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberLibraryReducedMotion()
  val haptics = LocalHapticFeedback.current

  Row(
    modifier =
      Modifier.fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(
          horizontal = SonanceStageTokens.spacing.screenHorizontal,
          vertical = 10.dp,
        ),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    options.forEach { (filter, label) ->
      val isSelected = selectedFilter == filter
      val interactionSource = remember(filter) { MutableInteractionSource() }
      val isHovered by interactionSource.collectIsHoveredAsState()
      val isPressed by interactionSource.collectIsPressedAsState()
      val isFocused by interactionSource.collectIsFocusedAsState()

      val scale by
        animateFloatAsState(
          targetValue =
            when {
              isPressed -> 0.94f
              isHovered -> 1.03f
              else -> 1f
            },
          animationSpec =
            SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
          label = "libSegmentScale",
        )

      val bg by
        animateColorAsState(
          targetValue =
            when {
              isSelected -> colors.accent
              isPressed || isHovered -> colors.elevated
              else -> colors.sleeve
            },
          animationSpec =
            SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
          label = "libSegmentBg",
        )

      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.height(36.dp)
            .graphicsLayer {
              scaleX = scale
              scaleY = scale
            }
            .then(
              if (isFocused) {
                Modifier.border(2.dp, colors.accent, SonanceStageTokens.shapes.control).padding(2.dp)
              } else {
                Modifier
              }
            )
            .clip(SonanceStageTokens.shapes.control)
            .background(bg)
            .border(
              1.dp,
              if (isSelected) colors.accent else if (isHovered) colors.borderStrong else colors.border,
              SonanceStageTokens.shapes.control,
            )
            .hoverable(interactionSource)
            .focusable(interactionSource = interactionSource)
            .onPreviewKeyEvent { keyEvent ->
              if (
                keyEvent.type == KeyEventType.KeyUp &&
                  (keyEvent.key == Key.Enter || keyEvent.key == Key.Spacebar)
              ) {
                onSelectFilter(filter)
                true
              } else {
                false
              }
            }
            .clickable(
              interactionSource = interactionSource,
              indication = null,
              role = Role.Tab,
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSelectFilter(filter)
              },
            )
            .padding(horizontal = 14.dp),
      ) {
        Text(
          text = label,
          style =
            SonanceStageTokens.type.caption.copy(
              fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            ),
          color = if (isSelected) colors.onAccent else colors.inkPrimary,
          maxLines = 1,
          softWrap = false,
        )
      }
    }
  }
}

@Composable
private fun LibraryCategoryContent(
  filterType: LibraryFilter,
  navController: NavController,
  filterContent: @Composable () -> Unit,
  searchQuery: String,
  onResetFilter: () -> Unit,
) {
  val reducedMotion = rememberLibraryReducedMotion()
  AnimatedContent(
    targetState = filterType,
    transitionSpec = {
      if (reducedMotion) {
        fadeIn(tween(80)) togetherWith fadeOut(tween(70))
      } else {
        val forward = targetState.ordinal >= initialState.ordinal
        (slideInHorizontally(SonanceStageTokens.motion.springSnappy(false)) {
          if (forward) it / 16 else -it / 16
        } + fadeIn(tween(200))) togetherWith
          (slideOutHorizontally(tween(150)) {
            if (forward) -it / 20 else it / 20
          } + fadeOut(tween(140)))
      }
    },
    label = "libraryCategorySwap",
  ) { activeFilter ->
    when (activeFilter) {
      LibraryFilter.LIBRARY ->
        LibraryMixScreen(
          navController = navController,
          filterContent = filterContent,
          searchQuery = searchQuery,
        )
      LibraryFilter.PLAYLISTS ->
        LibraryPlaylistsScreen(
          navController = navController,
          filterContent = filterContent,
          searchQuery = searchQuery,
        )
      LibraryFilter.SONGS ->
        LibrarySongsScreen(
          navController = navController,
          onDeselect = onResetFilter,
          filterContent = filterContent,
          searchQuery = searchQuery,
        )
      LibraryFilter.ALBUMS ->
        LibraryAlbumsScreen(
          navController = navController,
          onDeselect = onResetFilter,
          filterContent = filterContent,
          searchQuery = searchQuery,
        )
      LibraryFilter.ARTISTS ->
        LibraryArtistsScreen(
          navController = navController,
          onDeselect = onResetFilter,
          filterContent = filterContent,
          searchQuery = searchQuery,
        )
      LibraryFilter.LOCAL ->
        LocalSongScreen(
          navController = navController,
          onBack = onResetFilter,
          isEmbedded = true,
          filterContent = filterContent,
          externalSearchQuery = searchQuery,
        )
      LibraryFilter.SPOTIFY ->
        LibrarySpotifyScreen(
          navController = navController,
          filterContent = filterContent,
          searchQuery = searchQuery,
        )
      LibraryFilter.PODCASTS ->
        LibraryPodcastsScreen(
          navController = navController,
          onDeselect = onResetFilter,
          filterContent = filterContent,
        )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibraryActionBottomSheet(
  onDismiss: () -> Unit,
  onCreatePlaylist: () -> Unit,
  onImportPlaylist: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = colors.elevated,
    contentColor = colors.inkPrimary,
    shape = SonanceStageTokens.shapes.sheet,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = stringResource(R.string.filter_playlists),
        style = SonanceStageTokens.type.stageHeadline,
        color = colors.inkPrimary,
        modifier = Modifier.padding(bottom = 4.dp),
      )
      StageLibraryActionRow(
        iconRes = R.drawable.add,
        title = stringResource(R.string.create_playlist),
        isAccent = true,
        onClick = onCreatePlaylist,
      )
      StageLibraryActionRow(
        iconRes = R.drawable.download,
        title = stringResource(R.string.import_playlist),
        isAccent = false,
        onClick = onImportPlaylist,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibraryImportBottomSheet(
  onDismiss: () -> Unit,
  onImportSpotify: () -> Unit,
  onImportYoutubeMusic: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = colors.elevated,
    contentColor = colors.inkPrimary,
    shape = SonanceStageTokens.shapes.sheet,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = stringResource(R.string.import_playlist),
        style = SonanceStageTokens.type.stageHeadline,
        color = colors.inkPrimary,
        modifier = Modifier.padding(bottom = 4.dp),
      )
      StageLibraryActionRow(
        iconRes = R.drawable.ic_spotify,
        title = stringResource(R.string.import_from_spotify),
        isAccent = false,
        onClick = onImportSpotify,
      )
      StageLibraryActionRow(
        iconRes = R.drawable.link,
        title = stringResource(R.string.import_from_youtube_music),
        isAccent = true,
        onClick = onImportYoutubeMusic,
      )
    }
  }
}

@Composable
private fun StageLibraryActionRow(
  @DrawableRes iconRes: Int,
  title: String,
  isAccent: Boolean,
  onClick: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val haptics = LocalHapticFeedback.current
  StageSurfaceRow(
    onClick = {
      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      onClick()
    },
    shape = SonanceStageTokens.shapes.sleeve,
    containerColor = colors.sleeve,
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(38.dp)
          .clip(CircleShape)
          .background(if (isAccent) colors.accent.copy(alpha = 0.16f) else colors.tray)
          .border(1.dp, if (isAccent) colors.accent else colors.border, CircleShape),
    ) {
      Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        tint = if (isAccent) colors.accent else colors.inkPrimary,
        modifier = Modifier.size(18.dp),
      )
    }
    Spacer(Modifier.width(12.dp))
    Text(
      text = title,
      style = SonanceStageTokens.type.labelStrong,
      color = colors.inkPrimary,
      modifier = Modifier.weight(1f),
    )
    Icon(
      painter = painterResource(R.drawable.arrow_forward),
      contentDescription = null,
      tint = colors.inkSecondary,
      modifier = Modifier.size(16.dp),
    )
  }
}

@Composable
private fun LibraryYoutubeImportDialog(
  navController: NavController,
  onDismiss: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val context = LocalContext.current
  val url = remember { mutableStateOf(TextFieldValue("")) }
  val invalidUrlMessage = stringResource(R.string.invalid_playlist_url)

  TextFieldDialog(
    icon = {
      Icon(
        painter = painterResource(R.drawable.link),
        contentDescription = null,
        tint = colors.accent,
      )
    },
    title = {
      Column {
        Text(
          text = stringResource(R.string.import_youtube_music_playlist_title),
          style = SonanceStageTokens.type.stageHeadline,
          color = colors.inkPrimary,
        )
        Text(
          text = stringResource(R.string.import_youtube_music_playlist_desc),
          style = SonanceStageTokens.type.caption,
          color = colors.inkSecondary,
          modifier = Modifier.padding(top = 4.dp),
        )
      }
    },
    initialTextFieldValue = url.value,
    autoFocus = true,
    onDismiss = onDismiss,
    onDone = { finalUrl ->
      val route = onlinePlaylistRoute(onlinePlaylistIdFromUrl(finalUrl))
      if (route != null) {
        navController.navigate(route)
      } else {
        Toast.makeText(context, invalidUrlMessage, Toast.LENGTH_SHORT).show()
      }
      onDismiss()
    },
  )
}
