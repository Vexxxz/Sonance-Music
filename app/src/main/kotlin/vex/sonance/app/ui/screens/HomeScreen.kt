package vex.sonance.app.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.ShowSpeedDialKey
import vex.sonance.app.db.entities.Album
import vex.sonance.app.db.entities.Artist
import vex.sonance.app.db.entities.Song
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.queues.YouTubeQueue
import vex.sonance.app.ui.component.HideOnScrollFAB
import vex.sonance.app.ui.component.ItemThumbnail
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.OverlayPlayButton
import vex.sonance.app.ui.component.StageStatusStrip
import vex.sonance.app.ui.menu.YouTubeSongMenu
import vex.sonance.app.ui.screens.home.EditorialSpotlightCard
import vex.sonance.app.ui.screens.home.GreetingNameDialog
import vex.sonance.app.ui.screens.home.HomeChartsPagerPage
import vex.sonance.app.ui.screens.home.HomeDailyDiscoverCard
import vex.sonance.app.ui.screens.home.HomeGreetingHeader
import vex.sonance.app.ui.screens.home.SpeedDialSection
import vex.sonance.app.ui.screens.home.StageHomeSectionHeader
import vex.sonance.app.ui.screens.home.StageShelfModuleTile
import vex.sonance.app.ui.screens.home.buildTimeGreeting
import vex.sonance.app.ui.screens.home.dailyDiscoverShelfSection
import vex.sonance.app.ui.screens.home.homeLoadingShimmerSection
import vex.sonance.app.ui.screens.home.homePageShelfSections
import vex.sonance.app.ui.screens.home.localShelfSection
import vex.sonance.app.ui.screens.home.openOrToggleFromHome
import vex.sonance.app.ui.screens.home.resolveGreetingDisplayName
import vex.sonance.app.ui.screens.home.showContextMenu
import vex.sonance.app.ui.screens.home.similarSeededShelfSection
import vex.sonance.app.ui.screens.home.spotifyEditorialShelfSection
import vex.sonance.app.ui.screens.home.spotifyHomeFeedSections
import vex.sonance.app.ui.screens.home.spotifyRecommendedTracksSection
import vex.sonance.app.ui.screens.home.toggleOrPlaySong
import vex.sonance.app.ui.screens.home.ytItemsShelfSection
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.ui.theme.rememberStageReducedMotion
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.viewmodels.DailyDiscoverItem
import vex.sonance.app.viewmodels.HomeChartRegion
import vex.sonance.app.viewmodels.HomeViewModel
import vex.sonance.innertube.models.SongItem

private val HomeGreetingNamePreferenceKey = stringPreferencesKey("greeting_name")

/**
 * Primary Home Listening Stage featuring in-place swipeable Home and ranked Spotify Tangga Lagu
 * pages, adaptive DB-seeded similarity shelves, and smart random shuffle.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") snackbarHostState: SnackbarHostState,
  viewModel: HomeViewModel = hiltViewModel(),
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val menuState = LocalMenuState.current
  val playerConnection = LocalPlayerConnection.current
  val haptic = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()

  val isPlaying by playerConnection?.isEffectivelyPlaying?.collectAsState()
    ?: remember { mutableStateOf(false) }
  val mediaMetadata by playerConnection?.mediaMetadata?.collectAsState()
    ?: remember { mutableStateOf(null) }
  val currentSongId = mediaMetadata?.id
  val currentAlbumId = mediaMetadata?.album?.id

  val isRefreshing by viewModel.isRefreshing.collectAsState()
  val isLoading by viewModel.isLoading.collectAsState()
  val isRandomizing by viewModel.isRandomizing.collectAsState()
  val heroSongs by viewModel.heroSongs.collectAsState()
  val speedDialItems by viewModel.speedDialItems.collectAsState()
  val aiRecommendedPlaylist by viewModel.aiRecommendedPlaylist.collectAsState()
  val keepListening by viewModel.keepListening.collectAsState()
  val forgottenFavorites by viewModel.forgottenFavorites.collectAsState()
  val dailyDiscover by viewModel.dailyDiscover.collectAsState()
  val spotifyEditorialShelves by viewModel.spotifyEditorialShelves.collectAsState()
  val spotifyHomeSections by viewModel.spotifyHomeSections.collectAsState()
  val spotifyRecommendedTracks by viewModel.spotifyRecommendedTracks.collectAsState()
  val accountPlaylists by viewModel.accountPlaylists.collectAsState()
  val similarRecommendations by viewModel.similarRecommendations.collectAsState()
  val cappedSimilarRecs =
    remember(similarRecommendations) {
      val list = similarRecommendations.orEmpty()
      val artistRecs = list.filter { it.title is Artist }.take(3)
      val songRecs = list.filter { it.title !is Artist }.take(3)
      buildList {
        for (i in 0 until maxOf(artistRecs.size, songRecs.size)) {
          artistRecs.getOrNull(i)?.let(::add)
          songRecs.getOrNull(i)?.let(::add)
        }
      }
    }
  val communityPlaylists by viewModel.communityPlaylists.collectAsState()
  val chartsPage by viewModel.chartsPage.collectAsState()
  val explorePage by viewModel.explorePage.collectAsState()
  val homePage by viewModel.homePage.collectAsState()
  val accountName by viewModel.accountName.collectAsState()

  val selectedChartRegion by viewModel.selectedChartRegion.collectAsState()
  val chartIndonesiaTracks by viewModel.chartIndonesiaTracks.collectAsState()
  val chartGlobalTracks by viewModel.chartGlobalTracks.collectAsState()
  val isLoadingCharts by viewModel.isLoadingCharts.collectAsState()
  val resolvingChartTrackId by viewModel.resolvingChartTrackId.collectAsState()

  val (customGreetingName, setCustomGreetingName) =
    rememberPreference(HomeGreetingNamePreferenceKey, defaultValue = "")
  val (showSpeedDial) = rememberPreference(ShowSpeedDialKey, defaultValue = true)
  var showGreetingDialog by rememberSaveable { mutableStateOf(false) }
  var statusBanner by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

  LaunchedEffect(statusBanner) {
    if (statusBanner != null) {
      delay(3000L)
      statusBanner = null
    }
  }

  val displayName = remember(customGreetingName, accountName) {
    resolveGreetingDisplayName(customGreetingName, accountName)
  }
  val greeting = remember(displayName) { buildTimeGreeting(displayName) }

  val mainPagerState = rememberPagerState(pageCount = { 2 })
  val lazyListState = rememberLazyListState()
  val chartsListState = rememberLazyListState()
  val pullToRefreshState = rememberPullToRefreshState()

  BackHandler(enabled = mainPagerState.currentPage == 1) {
    scope.launch { mainPagerState.animateScrollToPage(0) }
  }

  val playRandomItem: () -> Unit = {
    if (!isRandomizing) {
      scope.launch {
        val played = viewModel.playSmartShuffle(playerConnection)
        if (played == null) {
          statusBanner = "Belum ada lagu yang siap diputar saat ini." to true
        }
      }
    }
  }

  val toggleChartsPage: () -> Unit = {
    val targetPage = if (mainPagerState.currentPage == 1) 0 else 1
    scope.launch {
      mainPagerState.animateScrollToPage(
        page = targetPage,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 280),
      )
    }
  }

  val sectionTitleKeepListening = stringResource(R.string.keep_listening)
  val sectionTitleForgotten = stringResource(R.string.forgotten_favorites)
  val sectionTitleDailyDiscover = "Pilihan Hari Ini"
  val sectionTitleYourPlaylists = stringResource(R.string.your_youtube_playlists)
  val sectionTitleNewRelease = stringResource(R.string.new_release_albums)

  if (showGreetingDialog) {
    GreetingNameDialog(
      initialName = customGreetingName,
      onConfirm = { trimmed ->
        setCustomGreetingName(trimmed)
        showGreetingDialog = false
      },
      onDismiss = { showGreetingDialog = false },
    )
  }

  val showSongMenu: (SongItem) -> Unit = { song ->
    menuState.show {
      YouTubeSongMenu(
        song = song,
        navController = navController,
        onDismiss = menuState::dismiss,
      )
    }
  }

  @Composable
  fun HomeHeaderBlock(isChartsSelected: Boolean, modifier: Modifier = Modifier) {
    Column(
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = modifier.fillMaxWidth().padding(bottom = 4.dp),
    ) {
      HomeGreetingHeader(
        greeting = greeting,
        onEditGreetingName = { showGreetingDialog = true },
        onShuffleSurprise = playRandomItem,
        isRandomizing = isRandomizing,
        isChartsSelected = isChartsSelected,
        onToggleCharts = toggleChartsPage,
        onOpenStats = { navController.navigate("stats") },
        onOpenHistory = { navController.navigate("history") },
        onOpenWrapped = { navController.navigate("wrapped") },
      )
      AnimatedVisibility(
        visible = statusBanner != null,
        enter =
          if (reducedMotion) EnterTransition.None
          else expandVertically(SonanceStageTokens.motion.springSnappy(false)) + fadeIn(tween(180)),
        exit =
          if (reducedMotion) ExitTransition.None
          else shrinkVertically(SonanceStageTokens.motion.springSnappy(false)) + fadeOut(tween(140)),
      ) {
        statusBanner?.let { (message, isErr) ->
          StageStatusStrip(
            message = message,
            isError = isErr,
            isSuccess = !isErr,
            actionLabel = "Tutup",
            onAction = { statusBanner = null },
            modifier = Modifier.padding(horizontal = SonanceStageTokens.spacing.screenHorizontal),
          )
        }
      }
    }
  }

  Box(modifier = Modifier.fillMaxSize().background(colors.canvas)) {
    ThematicFullPageBackground(modifier = Modifier.fillMaxSize())

    PullToRefreshBox(
      isRefreshing = isRefreshing,
      onRefresh = { viewModel.refresh() },
      state = pullToRefreshState,
      indicator = {
        PullToRefreshDefaults.Indicator(
          state = pullToRefreshState,
          isRefreshing = isRefreshing,
          containerColor = colors.elevated,
          color = colors.accent,
          modifier =
            Modifier.align(Alignment.TopCenter)
              .padding(
                top =
                  WindowInsets.systemBars
                    .only(WindowInsetsSides.Top)
                    .asPaddingValues()
                    .calculateTopPadding()
              ),
        )
      },
      modifier = Modifier.fillMaxSize(),
    ) {
      val topPadding =
        WindowInsets.systemBars.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding() +
          4.dp
      val bottomPadding =
        LocalPlayerAwareWindowInsets.current
          .only(WindowInsetsSides.Bottom)
          .asPaddingValues()
          .calculateBottomPadding()

      Column(modifier = Modifier.fillMaxSize()) {
        HomeHeaderBlock(
          isChartsSelected = mainPagerState.currentPage == 1,
          modifier = Modifier.padding(top = topPadding, bottom = 2.dp),
        )

        HorizontalPager(
          state = mainPagerState,
          beyondViewportPageCount = 1,
          modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { page ->
          if (page == 1) {
            val activeChartTracks =
              when (selectedChartRegion) {
                HomeChartRegion.INDONESIA -> chartIndonesiaTracks
                HomeChartRegion.GLOBAL -> chartGlobalTracks
              }
            HomeChartsPagerPage(
              listState = chartsListState,
              topPadding = 4.dp,
              bottomPadding = bottomPadding,
              selectedRegion = selectedChartRegion,
              tracks = activeChartTracks,
              isLoading = isLoadingCharts,
              resolvingTrackId = resolvingChartTrackId,
              currentTrackTitle = mediaMetadata?.title,
              headerContent = {},
              onSelectRegion = viewModel::selectChartRegion,
              onPlayTrack = { idx ->
                viewModel.playChartTrack(selectedChartRegion, idx, playerConnection) {
                  statusBanner = "Lagu belum tersedia untuk diputar" to true
                }
              },
              onShuffleChart = {
                viewModel.shuffleChart(selectedChartRegion, playerConnection) {
                  statusBanner = "Belum ada lagu tangga lagu yang siap diputar" to true
                }
              },
              onOpenFullTrackSearch = { track ->
                val q = "${track.name} ${track.artists.firstOrNull()?.name.orEmpty()}".trim()
                navController.navigate("search/${Uri.encode(q)}")
              },
            )
          } else {
            LazyColumn(
              state = lazyListState,
              contentPadding = PaddingValues(top = 4.dp, bottom = bottomPadding + 16.dp),
              verticalArrangement = Arrangement.spacedBy(SonanceStageTokens.spacing.sectionGap),
              modifier = Modifier.fillMaxSize(),
            ) {
              if (heroSongs.isNotEmpty()) {
              item(key = "home_spotlight_pager", contentType = "home_spotlight") {
                val spotlightPager = rememberPagerState(pageCount = { heroSongs.size })
                HorizontalPager(
                  state = spotlightPager,
                  modifier = Modifier.fillMaxWidth().animateItem(),
                ) { index ->
                  val song = heroSongs[index]
                  EditorialSpotlightCard(
                    song = song,
                    isPlaying = isPlaying,
                    isCurrentTrack = song.id == currentSongId,
                    onPlayClick = { song.toggleOrPlaySong(playerConnection, currentSongId) },
                    onLongClick = { showSongMenu(song) },
                  )
                }
              }
            }

            if (showSpeedDial && speedDialItems.isNotEmpty()) {
              item(key = "home_speed_dial_title", contentType = "home_section_header") {
                StageHomeSectionHeader(
                  title = stringResource(R.string.speed_dial),
                  modifier = Modifier.animateItem(),
                )
              }
              item(key = "home_speed_dial_grid", contentType = "home_speed_dial") {
                SpeedDialSection(
                  items = speedDialItems,
                  isPlaying = isPlaying,
                  currentMediaId = currentSongId,
                  onItemClick = { ytItem ->
                    ytItem.openOrToggleFromHome(
                      navController = navController,
                      playerConnection = playerConnection,
                      currentMediaId = currentSongId,
                    )
                  },
                  onItemLongClick = { ytItem ->
                    ytItem.showContextMenu(
                      menuState = menuState,
                      navController = navController,
                      coroutineScope = scope,
                    )
                  },
                  modifier = Modifier.animateItem(),
                )
              }
            }

            keepListening?.takeIf { it.isNotEmpty() }?.let { items ->
              localShelfSection(
                sectionKey = "keep_listening",
                title = sectionTitleKeepListening,
                eyebrow = null,
                items = items,
                currentSongId = currentSongId,
                currentAlbumId = currentAlbumId,
                isPlaying = isPlaying,
                navController = navController,
                playerConnection = playerConnection,
                menuState = menuState,
                haptic = haptic,
                scope = scope,
                baseTileWidth = 132.dp,
              )
            }

            aiRecommendedPlaylist?.let { (playlist, songs) ->
              if (songs.isNotEmpty()) {
                item(key = "home_ai_taste_title", contentType = "home_section_header") {
                  StageHomeSectionHeader(
                    title = playlist.playlist.name,
                    onClick = { navController.navigate("local_playlist/${playlist.id}") },
                    modifier = Modifier.animateItem(),
                  )
                }
                item(key = "home_ai_taste_row", contentType = "home_local_row") {
                  LazyRow(
                    contentPadding =
                      PaddingValues(horizontal = SonanceStageTokens.spacing.screenHorizontal),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth().animateItem(),
                  ) {
                    items(
                      items = songs,
                      key = { song -> "ai_${song.id}" },
                      contentType = { "ai_song_tile" },
                    ) { song ->
                      StageShelfModuleTile(
                        title = song.song.title,
                        subtitle = song.artists.joinToString(", ") { it.name },
                        tileWidth = 122.dp,
                        aspectRatio = 1f,
                        isActive = song.id == currentSongId,
                        statusTag = if (song.id == currentSongId && isPlaying) "DIPUTAR" else null,
                        onClick = {
                          if (song.id == currentSongId) {
                            playerConnection?.togglePlayPause()
                          } else {
                            playerConnection?.playQueue(YouTubeQueue.radio(song.toMediaMetadata()))
                          }
                        },
                        onLongClick = {
                          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                          viewModel.togglePin(
                            SongItem(
                              id = song.id,
                              title = song.song.title,
                              artists =
                                song.artists.map {
                                  vex.sonance.innertube.models.Artist(it.name, it.id)
                                },
                              thumbnail = song.song.thumbnailUrl.orEmpty(),
                              explicit = song.song.explicit,
                            )
                          )
                        },
                        thumbnail = {
                          ItemThumbnail(
                            thumbnailUrl = song.thumbnailUrl,
                            isActive = song.id == currentSongId,
                            isPlaying = isPlaying,
                            shape = SonanceStageTokens.shapes.sleeveMirror,
                            modifier = Modifier.fillMaxSize(),
                          )
                          if (song.id != currentSongId) OverlayPlayButton(visible = true)
                        },
                      )
                    }
                  }
                }
              }
            }

            spotifyHomeFeedSections(
              sections = spotifyHomeSections,
              onItemClick = { item ->
                viewModel.openSpotifyHomeItem(item) { route -> navController.navigate(route) }
              },
            )

            spotifyRecommendedTracksSection(
              tracks = spotifyRecommendedTracks,
              currentSongId = currentSongId,
              isPlaying = isPlaying,
              playerConnection = playerConnection,
              menuState = menuState,
              navController = navController,
              coroutineScope = scope,
              haptic = haptic,
            )

            spotifyEditorialShelfSection(
              shelves = spotifyEditorialShelves,
              navController = navController,
            )

            cappedSimilarRecs.forEachIndexed { idx, rec ->
              val recTitle = rec.title
              val titlePrefix =
                when (recTitle) {
                  is Song -> recTitle.song.title
                  is Album -> recTitle.album.title
                  is Artist -> recTitle.artist.name
                  else -> rec.title.title
                }
              val seedThumb =
                when (recTitle) {
                  is Song -> recTitle.thumbnailUrl
                  is Album -> recTitle.thumbnailUrl
                  is Artist -> recTitle.artist.thumbnailUrl
                  else -> rec.title.thumbnailUrl
                }
              val recHeaderClick: (() -> Unit)? =
                when (recTitle) {
                  is Album -> { { navController.navigate("album/${recTitle.id}") } }
                  is Artist -> { { navController.navigate("artist/${recTitle.id}") } }
                  else -> null
                }
              similarSeededShelfSection(
                sectionKey = "similar_$idx",
                title = titlePrefix,
                seedThumbnailUrl = seedThumb,
                isArtistSeed = recTitle is Artist,
                items = rec.items,
                currentSongId = currentSongId,
                currentAlbumId = currentAlbumId,
                isPlaying = isPlaying,
                navController = navController,
                playerConnection = playerConnection,
                menuState = menuState,
                haptic = haptic,
                scope = scope,
                sectionIndex = idx,
                onHeaderClick = recHeaderClick,
              )
            }

            forgottenFavorites?.takeIf { it.isNotEmpty() }?.let { songs ->
              localShelfSection(
                sectionKey = "forgotten_favorites",
                title = sectionTitleForgotten,
                eyebrow = null,
                items = songs,
                currentSongId = currentSongId,
                currentAlbumId = currentAlbumId,
                isPlaying = isPlaying,
                navController = navController,
                playerConnection = playerConnection,
                menuState = menuState,
                haptic = haptic,
                scope = scope,
                baseTileWidth = 114.dp,
              )
            }

            dailyDiscover?.takeIf { it.isNotEmpty() }?.let { discoveries ->
              dailyDiscoverShelfSection(
                title = sectionTitleDailyDiscover,
                items = discoveries,
                navController = navController,
                playerConnection = playerConnection,
                currentSongId = currentSongId,
              )
            }

            accountPlaylists?.takeIf { it.isNotEmpty() }?.let { playlists ->
              ytItemsShelfSection(
                sectionKey = "account_playlists",
                title = sectionTitleYourPlaylists,
                eyebrow = null,
                items = playlists,
                currentSongId = currentSongId,
                currentAlbumId = currentAlbumId,
                isPlaying = isPlaying,
                navController = navController,
                playerConnection = playerConnection,
                menuState = menuState,
                haptic = haptic,
                scope = scope,
                baseTileWidth = 122.dp,
                onHeaderClick = { navController.navigate("account") },
              )
            }

            explorePage?.newReleaseAlbums?.takeIf { it.isNotEmpty() }?.let { albums ->
              ytItemsShelfSection(
                sectionKey = "new_releases",
                title = sectionTitleNewRelease,
                eyebrow = null,
                items = albums,
                currentSongId = currentSongId,
                currentAlbumId = currentAlbumId,
                isPlaying = isPlaying,
                navController = navController,
                playerConnection = playerConnection,
                menuState = menuState,
                haptic = haptic,
                scope = scope,
                baseTileWidth = 142.dp,
                onHeaderClick = { navController.navigate("new_release") },
              )
            }

            homePage?.sections?.takeIf { it.isNotEmpty() }?.let { sections ->
              homePageShelfSections(
                sections = sections,
                currentSongId = currentSongId,
                currentAlbumId = currentAlbumId,
                isPlaying = isPlaying,
                navController = navController,
                playerConnection = playerConnection,
                menuState = menuState,
                haptic = haptic,
                scope = scope,
              )
            }

            chartsPage
              ?.sections
              ?.filter { it.title == "Top music videos" && it.items.isNotEmpty() }
              ?.forEachIndexed { idx, section ->
                item(key = "home_charts_videos_title_$idx", contentType = "home_section_header") {
                  StageHomeSectionHeader(
                    title = stringResource(R.string.top_music_videos),
                    onClick = { scope.launch { mainPagerState.animateScrollToPage(1) } },
                    modifier = Modifier.animateItem(),
                  )
                }
                item(key = "home_charts_videos_row_$idx", contentType = "home_videos_row") {
                  TopMusicVideosRowSection(
                    videos = section.items.filterIsInstance<SongItem>().distinctBy { it.id },
                    activeSongId = currentSongId,
                    isPlaying = isPlaying,
                    coroutineScope = scope,
                    onVideoClick = { song -> song.toggleOrPlaySong(playerConnection, currentSongId) },
                    onShowVideoMenu = showSongMenu,
                    modifier = Modifier.animateItem(),
                  )
                }
              }

            communityPlaylists?.forEachIndexed { idx, community ->
              val sectionItems =
                if (community.songs.isNotEmpty()) community.songs else listOf(community.playlist)
              ytItemsShelfSection(
                sectionKey = "community_$idx",
                title = community.playlist.title,
                eyebrow = null,
                items = sectionItems,
                currentSongId = currentSongId,
                currentAlbumId = currentAlbumId,
                isPlaying = isPlaying,
                navController = navController,
                playerConnection = playerConnection,
                menuState = menuState,
                haptic = haptic,
                scope = scope,
                onHeaderClick = { navController.navigate("online_playlist/${community.playlist.id}") },
              )
            }

            if (
              isLoading &&
                heroSongs.isEmpty() &&
                keepListening.isNullOrEmpty() &&
                homePage == null
            ) {
              homeLoadingShimmerSection()
            }
          }
        }
      }
      }
    }

    HideOnScrollFAB(
      visible = mainPagerState.currentPage == 0,
      lazyListState = lazyListState,
      icon = R.drawable.shuffle,
      onClick = playRandomItem,
    )
  }
}

/** Compatibility export preserving external callers referencing [DailyDiscoverCard]. */
@Composable
fun DailyDiscoverCard(
  dailyDiscover: DailyDiscoverItem,
  onClick: () -> Unit,
  navController: NavController,
  modifier: Modifier = Modifier,
) {
  HomeDailyDiscoverCard(
    dailyDiscover = dailyDiscover,
    onClick = onClick,
    navController = navController,
    modifier = modifier,
  )
}
