package echo.music.iad1tya.ui.screens.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.ChipSortTypeKey
import echo.music.iad1tya.constants.LibraryFilter
import echo.music.iad1tya.ui.component.ChipsRow
import echo.music.iad1tya.ui.component.DefaultDialog
import echo.music.iad1tya.ui.component.Material3SettingsGroup
import echo.music.iad1tya.ui.component.Material3SettingsItem
import echo.music.iad1tya.ui.component.reactiveTouchLoop
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.ui.theme.SonanceShapes
import echo.music.iad1tya.ui.theme.ThematicBackgroundWatermark
import echo.music.iad1tya.utils.onlinePlaylistIdFromUrl
import echo.music.iad1tya.utils.onlinePlaylistRoute
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.viewmodels.LibraryMixViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private enum class LibrarySourceTab {
  IN_APP,
  SPOTIFY,
}

/**
 * Sonance Acoustic Vault (Library Architecture)
 * Design Authority: DESIGN.md & Phase 4 Corrective Directive
 *
 * Implements:
 * 1. Vault Telemetry Header with bit-perfect archive status.
 * 2. Segmented category exploration with tactile touch loops.
 * 3. High-fidelity In-App and Spotify integration pager.
 * 4. 100% preservation of all underlying collections and dialogs.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(navController: NavController) {
  var filterType by rememberEnumPreference(ChipSortTypeKey, LibraryFilter.LIBRARY)
  val coroutineScope = rememberCoroutineScope()
  val palette = LocalSonancePalette.current

  val mixViewModel: LibraryMixViewModel = hiltViewModel()
  val isRefreshing by mixViewModel.isRefreshing.collectAsState()
  val pullRefreshState = rememberPullToRefreshState()

  var showFabMenu by remember { mutableStateOf(false) }
  var showImportMenu by remember { mutableStateOf(false) }
  var showYoutubeImportDialog by remember { mutableStateOf(false) }
  var showCreatePlaylistDialog by rememberSaveable { mutableStateOf(false) }
  var showCreatePlaylistOptionsDialog by rememberSaveable { mutableStateOf(false) }
  var showTasteGenerationDialog by rememberSaveable { mutableStateOf(false) }
  var showAiPlaylistDialog by rememberSaveable { mutableStateOf(false) }
  val context = LocalContext.current

  BackHandler(enabled = filterType != LibraryFilter.LIBRARY) {
    filterType = LibraryFilter.LIBRARY
  }

  val backStackEntry by navController.currentBackStackEntryAsState()
  val resetToInitial =
    backStackEntry?.savedStateHandle?.getStateFlow("resetToInitial", false)?.collectAsState()
  val scrollToTop =
    backStackEntry?.savedStateHandle?.getStateFlow("scrollToTop", false)?.collectAsState()

  LaunchedEffect(resetToInitial?.value, scrollToTop?.value) {
    if (resetToInitial?.value == true || scrollToTop?.value == true) {
      if (resetToInitial?.value == true && filterType != LibraryFilter.LIBRARY) {
        filterType = LibraryFilter.LIBRARY
      }
      backStackEntry?.savedStateHandle?.set("resetToInitial", false)
      backStackEntry?.savedStateHandle?.set("scrollToTop", false)
    }
  }

  val currentInsets = LocalPlayerAwareWindowInsets.current
  val density = LocalDensity.current
  val layoutDirection = LocalLayoutDirection.current
  val statusBarTop = WindowInsets.systemBars.getTop(density)

  val libraryInsets = remember(currentInsets, density, layoutDirection, statusBarTop) {
    object : WindowInsets {
      override fun getLeft(density: Density, layoutDirection: LayoutDirection) =
        currentInsets.getLeft(density, layoutDirection)

      override fun getTop(density: Density) =
        statusBarTop

      override fun getRight(density: Density, layoutDirection: LayoutDirection) =
        currentInsets.getRight(density, layoutDirection)

      override fun getBottom(density: Density) =
        currentInsets.getBottom(density)
    }
  }

  val filterOptions = listOf(
    LibraryFilter.LIBRARY to stringResource(R.string.filter_all),
    LibraryFilter.PLAYLISTS to stringResource(R.string.filter_playlists),
    LibraryFilter.SONGS to stringResource(R.string.filter_songs),
    LibraryFilter.ALBUMS to stringResource(R.string.filter_albums),
    LibraryFilter.ARTISTS to stringResource(R.string.filter_artists),
    LibraryFilter.LOCAL to stringResource(R.string.filter_local),
    LibraryFilter.SPOTIFY to stringResource(R.string.filter_spotify),
  )

  val filterContent = @Composable {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 4.dp)
    ) {
      // Top Bar: Clean Title & Action Buttons
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 20.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(
          text = stringResource(R.string.filter_library),
          style = MaterialTheme.typography.titleLarge.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 28.sp,
            letterSpacing = (-0.5).sp
          ),
          color = palette.textHigh
        )

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          IconButton(
            onClick = { navController.navigate("search") },
            modifier = Modifier
              .size(38.dp)
              .clip(CircleShape)
              .background(palette.card)
              .border(0.5.dp, palette.border, CircleShape)
              .reactiveTouchLoop(accentColor = palette.accent)
          ) {
            Icon(
              painter = painterResource(R.drawable.search),
              contentDescription = "Search",
              tint = palette.textHigh,
              modifier = Modifier.size(18.dp)
            )
          }

          IconButton(
            onClick = { showFabMenu = true },
            modifier = Modifier
              .size(38.dp)
              .clip(CircleShape)
              .background(palette.card)
              .border(0.5.dp, palette.border, CircleShape)
              .reactiveTouchLoop(accentColor = palette.accent)
          ) {
            Icon(
              painter = painterResource(R.drawable.add),
              contentDescription = "New Playlist / Import",
              tint = palette.textHigh,
              modifier = Modifier.size(18.dp)
            )
          }
        }
      }

      // Single Subtle Filter Capsule Strip (Option 1: subtle, grounded, non-lebay)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        for ((filter, label) in filterOptions) {
          val isSelected = filterType == filter
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (isSelected) palette.accent.copy(alpha = 0.12f) else palette.card,
            border = BorderStroke(
              width = if (isSelected) 1.dp else 0.5.dp,
              color = if (isSelected) palette.accent else palette.border
            ),
            modifier = Modifier
              .height(32.dp)
              .clip(RoundedCornerShape(999.dp))
              .clickable { filterType = filter }
          ) {
            Box(
              modifier = Modifier.padding(horizontal = 14.dp),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                  fontSize = 12.5.sp,
                  fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = if (isSelected) palette.accent else palette.textMedium,
                maxLines = 1,
                softWrap = false
              )
            }
          }
        }
      }
    }
  }

  CompositionLocalProvider(LocalPlayerAwareWindowInsets provides libraryInsets) {
    PullToRefreshBox(
      state = pullRefreshState,
      isRefreshing = isRefreshing,
      onRefresh = mixViewModel::refresh,
      modifier = Modifier
        .fillMaxSize()
        .background(palette.background)
    ) {
      ThematicBackgroundWatermark(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .size(width = 280.dp, height = 240.dp)
          .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
      )
      when (filterType) {
        LibraryFilter.LIBRARY ->
          LibraryMixScreen(
            navController = navController,
            filterContent = filterContent,
          )
        LibraryFilter.PLAYLISTS ->
          LibraryPlaylistsScreen(
            navController = navController,
            filterContent = filterContent,
          )
        LibraryFilter.SONGS ->
          LibrarySongsScreen(
            navController = navController,
            onDeselect = { filterType = LibraryFilter.LIBRARY },
          )
        LibraryFilter.ALBUMS ->
          LibraryAlbumsScreen(
            navController = navController,
            onDeselect = { filterType = LibraryFilter.LIBRARY },
          )
        LibraryFilter.ARTISTS ->
          LibraryArtistsScreen(
            navController = navController,
            onDeselect = { filterType = LibraryFilter.LIBRARY },
          )
        LibraryFilter.LOCAL ->
          LocalSongScreen(
            navController = navController,
            onBack = { filterType = LibraryFilter.LIBRARY },
            isEmbedded = true,
            filterContent = filterContent,
          )
        LibraryFilter.SPOTIFY ->
          LibrarySpotifyScreen(
            navController = navController,
            filterContent = filterContent,
          )
        LibraryFilter.PODCASTS ->
          LibraryPodcastsScreen(
            navController = navController,
            onDeselect = { filterType = LibraryFilter.LIBRARY },
          )
      }
    }
  }

  if (showFabMenu) {
    @kotlin.OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    androidx.compose.material3.ModalBottomSheet(
      onDismissRequest = { showFabMenu = false },
      containerColor = palette.elevated,
      sheetState =
        @kotlin.OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
        androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
      Column(modifier = Modifier.padding(bottom = 24.dp, start = 16.dp, end = 16.dp)) {
        Material3SettingsGroup(
          compact = true,
          items =
            listOf(
              Material3SettingsItem(
                title = { Text(stringResource(R.string.create_playlist)) },
                icon = painterResource(R.drawable.add),
                onClick = {
                  showFabMenu = false
                  showCreatePlaylistOptionsDialog = true
                }
              ),
              Material3SettingsItem(
                title = { Text("Create from Taste") },
                icon = painterResource(R.drawable.tast),
                tintIcon = false,
                iconShape = CircleShape,
                onClick = {
                  showFabMenu = false
                  showTasteGenerationDialog = true
                }
              ),
              Material3SettingsItem(
                title = { Text(stringResource(R.string.import_playlist)) },
                icon = painterResource(R.drawable.download),
                onClick = {
                  showFabMenu = false
                  showImportMenu = true
                }
              )
            )
        )
      }
    }
  }

  if (showImportMenu) {
    @kotlin.OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    androidx.compose.material3.ModalBottomSheet(
      onDismissRequest = { showImportMenu = false },
      containerColor = palette.elevated,
      sheetState =
        @kotlin.OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
        androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
      Column(modifier = Modifier.padding(bottom = 24.dp)) {
        androidx.compose.material3.ListItem(
          headlineContent = { Text(stringResource(R.string.import_from_spotify)) },
          modifier =
            Modifier.clickable {
              showImportMenu = false
              navController.navigate("settings/spotify_import")
            }
        )
        androidx.compose.material3.ListItem(
          headlineContent = { Text(stringResource(R.string.import_from_youtube_music)) },
          modifier =
            Modifier.clickable {
              showImportMenu = false
              showYoutubeImportDialog = true
            }
        )
      }
    }
  }

  if (showYoutubeImportDialog) {
    var url by remember { mutableStateOf(TextFieldValue("")) }
    val invalidUrlMessage = stringResource(R.string.invalid_playlist_url)
    echo.music.iad1tya.ui.component.TextFieldDialog(
      icon = { Icon(painter = painterResource(R.drawable.link), contentDescription = null) },
      title = {
        Column {
          Text(text = stringResource(R.string.import_youtube_music_playlist_title))
          Text(
            text = stringResource(R.string.import_youtube_music_playlist_desc),
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMedium,
            modifier = Modifier.padding(top = 4.dp)
          )
        }
      },
      initialTextFieldValue = url,
      autoFocus = true,
      onDismiss = { showYoutubeImportDialog = false },
      onDone = { finalUrl ->
        val route = onlinePlaylistRoute(onlinePlaylistIdFromUrl(finalUrl))
        if (route != null) {
          navController.navigate(route)
        } else {
          android.widget.Toast.makeText(
              context,
              invalidUrlMessage,
              android.widget.Toast.LENGTH_SHORT
            )
            .show()
        }
        showYoutubeImportDialog = false
      }
    )
  }

  if (showCreatePlaylistDialog) {
    echo.music.iad1tya.ui.component.CreatePlaylistDialog(
      onDismiss = { showCreatePlaylistDialog = false },
      initialTextFieldValue = null,
      allowSyncing = true,
      onPlaylistCreated = { playlistId ->
        showCreatePlaylistDialog = false
        navController.navigate("local_playlist/$playlistId")
      }
    )
  }

  if (showCreatePlaylistOptionsDialog) {
    DefaultDialog(
      onDismiss = { showCreatePlaylistOptionsDialog = false },
      title = { Text(stringResource(R.string.create_playlist)) },
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        androidx.compose.material3.Surface(
          shape = SonanceShapes.Card,
          color = palette.card,
          border = androidx.compose.foundation.BorderStroke(1.dp, palette.border),
          modifier = Modifier.fillMaxWidth()
        ) {
          echo.music.iad1tya.ui.component.PreferenceEntry(
            icon = { Icon(painter = painterResource(R.drawable.add), contentDescription = null) },
            title = { Text(stringResource(R.string.create_playlist_normally)) },
            description = "Standard playlist creation",
            onClick = {
              showCreatePlaylistOptionsDialog = false
              showCreatePlaylistDialog = true
            }
          )
        }

        androidx.compose.material3.Surface(
          shape = SonanceShapes.Card,
          color = palette.card,
          border = androidx.compose.foundation.BorderStroke(1.dp, palette.border),
          modifier = Modifier.fillMaxWidth()
        ) {
          echo.music.iad1tya.ui.component.PreferenceEntry(
            icon = {
              androidx.compose.foundation.Image(painter = painterResource(R.drawable.ai_pfp), contentDescription = null, modifier = Modifier.size(24.dp).clip(CircleShape))
            },
            title = { Text(stringResource(R.string.create_playlist_with_ai)) },
            description = "AI-powered playlist generation",
            onClick = {
              showCreatePlaylistOptionsDialog = false
              showAiPlaylistDialog = true
            }
          )
        }
      }
    }
  }

  if (showAiPlaylistDialog) {
    echo.music.iad1tya.ui.component.CreateAiPlaylistDialog(
      onDismiss = { showAiPlaylistDialog = false },
      onPlaylistCreated = { playlistId ->
        showAiPlaylistDialog = false
        navController.navigate("local_playlist/$playlistId")
      }
    )
  }

  if (showTasteGenerationDialog) {
    echo.music.iad1tya.ui.component.CreateFromTasteDialog(
      onDismiss = { showTasteGenerationDialog = false },
      onPlaylistCreated = { playlistId ->
        showTasteGenerationDialog = false
        navController.navigate("local_playlist/$playlistId")
      }
    )
  }
}
