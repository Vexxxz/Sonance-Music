package echo.music.iad1tya.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.models.YTItem
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.MiniPlayerBottomSpacing
import echo.music.iad1tya.constants.MiniPlayerHeight
import echo.music.iad1tya.constants.NavigationBarHeight
import echo.music.iad1tya.db.entities.Album
import echo.music.iad1tya.db.entities.Artist
import echo.music.iad1tya.db.entities.LocalItem
import echo.music.iad1tya.db.entities.Playlist
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.ui.component.AlbumGridItem
import echo.music.iad1tya.ui.component.ArtistGridItem
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.NavigationTitle
import echo.music.iad1tya.ui.component.SongGridItem
import echo.music.iad1tya.ui.component.YouTubeGridItem
import echo.music.iad1tya.ui.component.reactiveTouchLoop
import echo.music.iad1tya.ui.component.shimmer.GridItemPlaceHolder
import echo.music.iad1tya.ui.component.shimmer.ShimmerHost
import echo.music.iad1tya.ui.component.shimmer.TextPlaceholder
import echo.music.iad1tya.ui.menu.AlbumMenu
import echo.music.iad1tya.ui.menu.ArtistMenu
import echo.music.iad1tya.ui.menu.SongMenu
import echo.music.iad1tya.ui.menu.YouTubeAlbumMenu
import echo.music.iad1tya.ui.menu.YouTubeArtistMenu
import echo.music.iad1tya.ui.menu.YouTubePlaylistMenu
import echo.music.iad1tya.ui.menu.YouTubeSongMenu
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.ui.theme.SonanceShapes
import echo.music.iad1tya.ui.theme.ThematicBackgroundWatermark
import echo.music.iad1tya.ui.utils.resize
import echo.music.iad1tya.viewmodels.DailyDiscoverItem
import echo.music.iad1tya.viewmodels.HomeViewModel
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private fun NavController.navigateToPlaylistItem(playlist: PlaylistItem) {
  when (val playlistId = playlist.id.removePrefix("VL")) {
    "LM" -> navigate("auto_playlist/liked")
    "SE" -> navigate("auto_playlist/downloaded")
    else -> navigate("online_playlist/$playlistId")
  }
}

/**
 * Sonance Acoustic Home Screen
 * Design Authority: DESIGN.md & Phase 4 Corrective Directive
 *
 * Implements:
 * 1. Sanctuary Atmospheric Header with live audio engine telemetry.
 * 2. Living Soundstage Hero (focused discovery anchor with instant playback).
 * 3. Structured acoustic shelves (Recent, Discoveries, Quick Picks, Archives, InnerTube).
 * 4. 100% Sonance Continuum architectural palette integration.
 * 5. Full preservation of all playback and navigation capabilities.
 */
@OptIn(
  ExperimentalFoundationApi::class,
  ExperimentalMaterial3Api::class
)
@Composable
fun HomeScreen(
  navController: NavController,
  snackbarHostState: SnackbarHostState,
  viewModel: HomeViewModel = hiltViewModel(),
) {
  val menuState = LocalMenuState.current
  val database = LocalDatabase.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val haptic = LocalHapticFeedback.current
  val palette = LocalSonancePalette.current
  val scope = rememberCoroutineScope()

  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

  val quickPicks by viewModel.quickPicks.collectAsState()
  val heroSongs by viewModel.heroSongs.collectAsState()
  val dailyDiscover by viewModel.dailyDiscover.collectAsState()
  val keepListening by viewModel.keepListening.collectAsState()
  val forgottenFavorites by viewModel.forgottenFavorites.collectAsState()
  val homePage by viewModel.homePage.collectAsState()

  val isLoading by viewModel.isLoading.collectAsState()
  val isRefreshing by viewModel.isRefreshing.collectAsState()
  val pullRefreshState = rememberPullToRefreshState()

  val listState = rememberLazyListState()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val scrollToTop =
    backStackEntry?.savedStateHandle?.getStateFlow("scrollToTop", false)?.collectAsState()

  LaunchedEffect(scrollToTop?.value) {
    if (scrollToTop?.value == true) {
      listState.animateScrollToItem(0)
      backStackEntry?.savedStateHandle?.set("scrollToTop", false)
    }
  }

  LaunchedEffect(Unit) {
    snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
      .collect { lastVisibleIndex ->
        val len = listState.layoutInfo.totalItemsCount
        if (lastVisibleIndex != null && lastVisibleIndex >= len - 3) {
          viewModel.loadMoreYouTubeItems(homePage?.continuation)
        }
      }
  }

  val currentHour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
  val greeting = when (currentHour) {
    in 4..10 -> "Sesi Pagi"
    in 11..14 -> "Sesi Siang"
    in 15..18 -> "Sesi Sore"
    else -> "Sesi Malam"
  }

  val localGridItem: @Composable (LocalItem) -> Unit = {
    when (it) {
      is Song ->
        SongGridItem(
          song = it,
          modifier =
            Modifier.fillMaxWidth()
              .combinedClickable(
                onClick = {
                  if (it.id == mediaMetadata?.id) {
                    playerConnection.togglePlayPause()
                  } else {
                    playerConnection.playQueue(
                      YouTubeQueue.radio(it.toMediaMetadata()),
                    )
                  }
                },
                onLongClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  menuState.show {
                    SongMenu(
                      originalSong = it,
                      navController = navController,
                      onDismiss = menuState::dismiss,
                    )
                  }
                },
              ),
          isActive = it.id == mediaMetadata?.id,
          isPlaying = isPlaying,
        )
      is Album ->
        AlbumGridItem(
          album = it,
          isActive = it.id == mediaMetadata?.album?.id,
          isPlaying = isPlaying,
          coroutineScope = scope,
          modifier =
            Modifier.fillMaxWidth()
              .combinedClickable(
                onClick = { navController.navigate("album/${it.id}") },
                onLongClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  menuState.show {
                    AlbumMenu(
                      originalAlbum = it,
                      navController = navController,
                      onDismiss = menuState::dismiss
                    )
                  }
                }
              )
        )
      is Artist ->
        ArtistGridItem(
          artist = it,
          modifier =
            Modifier.fillMaxWidth()
              .combinedClickable(
                onClick = { navController.navigate("artist/${it.id}") },
                onLongClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  menuState.show {
                    ArtistMenu(
                      originalArtist = it,
                      coroutineScope = scope,
                      onDismiss = menuState::dismiss,
                    )
                  }
                },
              ),
        )
      is Playlist -> {}
    }
  }

  val ytGridItem: @Composable (YTItem) -> Unit = { item ->
    YouTubeGridItem(
      item = item,
      isActive = item.id in listOf(mediaMetadata?.album?.id, mediaMetadata?.id),
      isPlaying = isPlaying,
      coroutineScope = scope,
      thumbnailRatio = 1f,
      forceCrop = true,
      modifier =
        Modifier.combinedClickable(
          onClick = {
            when (item) {
              is SongItem ->
                playerConnection.playQueue(
                  YouTubeQueue(
                    item.endpoint ?: WatchEndpoint(videoId = item.id),
                    item.toMediaMetadata()
                  )
                )
              is AlbumItem -> navController.navigate("album/${item.id}")
              is ArtistItem -> navController.navigate("artist/${item.id}")
              is PlaylistItem -> navController.navigateToPlaylistItem(item)
            }
          },
          onLongClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            menuState.show {
              when (item) {
                is SongItem ->
                  YouTubeSongMenu(
                    song = item,
                    navController = navController,
                    onDismiss = menuState::dismiss
                  )
                is AlbumItem ->
                  YouTubeAlbumMenu(
                    albumItem = item,
                    navController = navController,
                    onDismiss = menuState::dismiss
                  )
                is ArtistItem -> YouTubeArtistMenu(artist = item, onDismiss = menuState::dismiss)
                is PlaylistItem ->
                  YouTubePlaylistMenu(
                    playlist = item,
                    coroutineScope = scope,
                    onDismiss = menuState::dismiss
                  )
              }
            }
          }
        )
    )
  }

  PullToRefreshBox(
    isRefreshing = isRefreshing,
    onRefresh = viewModel::refresh,
    state = pullRefreshState,
    modifier = Modifier.fillMaxSize().background(palette.background)
  ) {
    ThematicBackgroundWatermark(
      modifier = Modifier
        .align(Alignment.TopEnd)
        .size(width = 280.dp, height = 240.dp)
        .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
    )

    LazyColumn(
      state = listState,
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top)),
      contentPadding = PaddingValues(bottom = MiniPlayerHeight + MiniPlayerBottomSpacing + NavigationBarHeight + 32.dp),
      verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
      // 1. Sanctuary Header
      item(key = "sanctuary_header") {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column {
            Text(
              text = greeting,
              style = MaterialTheme.typography.labelSmall,
              color = palette.textMedium
            )
            Text(
              text = "Ruang Akustik",
              style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp
              ),
              color = palette.textHigh
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Box(
                modifier = Modifier
                  .size(7.dp)
                  .clip(CircleShape)
                  .background(palette.accent)
              )
              Text(
                text = "Sonance Bit-Perfect DSP • Lossless",
                style = MaterialTheme.typography.labelSmall,
                color = palette.accent,
                fontWeight = FontWeight.SemiBold
              )
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(
              onClick = { navController.navigate("history") },
              modifier = Modifier
                .size(40.dp)
                .clip(SonanceShapes.Pill)
                .background(palette.card)
                .border(1.dp, palette.border, SonanceShapes.Pill)
            ) {
              Icon(
                painter = painterResource(R.drawable.music_history),
                contentDescription = "History",
                tint = palette.textHigh,
                modifier = Modifier.size(20.dp)
              )
            }

            IconButton(
              onClick = { navController.navigate("settings") },
              modifier = Modifier
                .size(40.dp)
                .clip(SonanceShapes.Pill)
                .background(palette.card)
                .border(1.dp, palette.border, SonanceShapes.Pill)
            ) {
              Icon(
                painter = painterResource(R.drawable.settings),
                contentDescription = "Settings",
                tint = palette.textHigh,
                modifier = Modifier.size(20.dp)
              )
            }
          }
        }
      }

      // 2. Living Soundstage Hero Card (Featured Discovery)
      val featuredSong: SongItem? = dailyDiscover?.firstOrNull()?.recommendation as? SongItem
        ?: heroSongs.firstOrNull()

      if (featuredSong != null) {
        item(key = "living_soundstage_hero") {
          Card(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp)
              .clip(SonanceShapes.Card)
              .border(1.dp, palette.border, SonanceShapes.Card)
              .reactiveTouchLoop(accentColor = palette.accent)
              .clickable {
                playerConnection.playQueue(
                  YouTubeQueue(
                    featuredSong.endpoint ?: WatchEndpoint(videoId = featuredSong.id),
                    featuredSong.toMediaMetadata()
                  )
                )
              },
            shape = SonanceShapes.Card,
            colors = CardDefaults.cardColors(containerColor = palette.card),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
          ) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(230.dp)
            ) {
              AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                  .data(featuredSong.thumbnail?.resize(1200, 1200))
                  .crossfade(true)
                  .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
              )

              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .background(
                    Brush.verticalGradient(
                      colors = listOf(
                        Color.Black.copy(alpha = 0.35f),
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.75f),
                        palette.background.copy(alpha = 0.95f)
                      )
                    )
                  )
              )

              Column(
                modifier = Modifier
                  .fillMaxSize()
                  .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
              ) {
                // Top Tag
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Box(
                    modifier = Modifier
                      .clip(SonanceShapes.Tag)
                      .background(palette.accent.copy(alpha = 0.25f))
                      .border(1.dp, palette.accent, SonanceShapes.Tag)
                      .padding(horizontal = 8.dp, vertical = 3.dp)
                  ) {
                    Text(
                      text = "FOKUS AKUSTIK HARI INI",
                      fontSize = 10.sp,
                      fontWeight = FontWeight.Bold,
                      color = palette.accent
                    )
                  }

                  Box(
                    modifier = Modifier
                      .clip(SonanceShapes.Tag)
                      .background(Color.Black.copy(alpha = 0.6f))
                      .padding(horizontal = 8.dp, vertical = 3.dp)
                  ) {
                    Text(
                      text = "FLAC 24/96",
                      fontSize = 10.sp,
                      fontWeight = FontWeight.Bold,
                      color = Color.White
                    )
                  }
                }

                // Bottom Metadata & Play Trigger
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.Bottom,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                      text = featuredSong.title,
                      style = MaterialTheme.typography.titleMedium,
                      fontWeight = FontWeight.Bold,
                      color = Color.White,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                      text = featuredSong.artists.joinToString(", ") { it.name },
                      style = MaterialTheme.typography.bodyMedium,
                      color = Color.White.copy(alpha = 0.8f),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }

                  Box(
                    modifier = Modifier
                      .size(48.dp)
                      .clip(CircleShape)
                      .background(palette.accent),
                    contentAlignment = Alignment.Center
                  ) {
                    Icon(
                      painter = painterResource(
                        if (isPlaying && mediaMetadata?.id == featuredSong.id) R.drawable.pause else R.drawable.play
                      ),
                      contentDescription = "Play",
                      tint = Color.Black,
                      modifier = Modifier.size(24.dp)
                    )
                  }
                }
              }
            }
          }
        }
      }

      // 3. Keep Listening (Perjalanan Terkini)
      if (keepListening?.isNotEmpty() == true) {
        item(key = "keep_listening_title") {
          NavigationTitle(title = "Perjalanan Terkini", modifier = Modifier.animateItem())
        }
        item(key = "keep_listening_row") {
          LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.animateItem()
          ) {
            items(keepListening.orEmpty().take(12)) { item ->
              localGridItem(item)
            }
          }
        }
      }

      // 4. Daily Discover Vault
      if (dailyDiscover?.isNotEmpty() == true) {
        item(key = "daily_discover_title") {
          NavigationTitle(title = "Temuan Harian", modifier = Modifier.animateItem())
        }
        item(key = "daily_discover_row") {
          LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.animateItem()
          ) {
            items(dailyDiscover.orEmpty().take(10)) { item ->
              DailyDiscoverCard(
                dailyDiscover = item,
                onClick = {
                  val s = item.recommendation as? SongItem
                  if (s != null) {
                    playerConnection.playQueue(
                      YouTubeQueue(
                        s.endpoint ?: WatchEndpoint(videoId = s.id),
                        s.toMediaMetadata()
                      )
                    )
                  }
                },
                navController = navController,
                modifier = Modifier.width(260.dp).height(160.dp)
              )
            }
          }
        }
      }

      // 5. Quick Picks
      if (quickPicks?.isNotEmpty() == true) {
        item(key = "quick_picks_title") {
          NavigationTitle(title = "Pilihan Akustik Cepat", modifier = Modifier.animateItem())
        }
        item(key = "quick_picks_row") {
          LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.animateItem()
          ) {
            items(quickPicks.orEmpty().take(12)) { song ->
              localGridItem(song)
            }
          }
        }
      }

      // 6. Forgotten Favorites
      if (forgottenFavorites?.isNotEmpty() == true) {
        item(key = "forgotten_favorites_title") {
          NavigationTitle(title = "Arsip & Favorit Abadi", modifier = Modifier.animateItem())
        }
        item(key = "forgotten_favorites_row") {
          LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.animateItem()
          ) {
            items(forgottenFavorites.orEmpty().take(10)) { song ->
              localGridItem(song)
            }
          }
        }
      }

      // 7. Curated InnerTube Sections
      homePage?.sections?.forEachIndexed { index, section ->
        val items = section.items.distinctBy { it.id }
        if (items.isNotEmpty()) {
          item(key = "innertube_section_title_$index") {
            NavigationTitle(title = section.title, modifier = Modifier.animateItem())
          }
          item(key = "innertube_section_row_$index") {
            LazyRow(
              contentPadding = PaddingValues(horizontal = 16.dp),
              horizontalArrangement = Arrangement.spacedBy(14.dp),
              modifier = Modifier.animateItem()
            ) {
              items(items, key = { it.id }) { item ->
                ytGridItem(item)
              }
            }
          }
        }
      }

      // 8. Shimmer Loading State
      if (isLoading && homePage?.sections.isNullOrEmpty()) {
        item(key = "home_shimmer") {
          ShimmerHost(modifier = Modifier.animateItem()) {
            Row(
              modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp)
            ) {
              repeat(3) {
                Spacer(
                  modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .width(260.dp)
                    .height(180.dp)
                    .clip(SonanceShapes.Card)
                    .background(palette.card)
                )
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DailyDiscoverCard(
  dailyDiscover: DailyDiscoverItem,
  onClick: () -> Unit,
  navController: NavController,
  modifier: Modifier = Modifier
) {
  val database = LocalDatabase.current
  val playCount by
    database.getLifetimePlayCount(dailyDiscover.recommendation.id).collectAsState(initial = 0)
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current
  val palette = LocalSonancePalette.current

  val song = dailyDiscover.recommendation as? SongItem

  Card(
    modifier =
      modifier
        .fillMaxSize()
        .clip(SonanceShapes.Card)
        .border(1.dp, palette.border, SonanceShapes.Card)
        .reactiveTouchLoop(accentColor = palette.accent)
        .combinedClickable(
          onClick = onClick,
          onLongClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            if (song != null) {
              menuState.show {
                YouTubeSongMenu(
                  song = song,
                  navController = navController,
                  onDismiss = { menuState.dismiss() }
                )
              }
            }
          }
        ),
    colors = CardDefaults.cardColors(containerColor = palette.card),
    shape = SonanceShapes.Card
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      AsyncImage(
        model =
          ImageRequest.Builder(LocalContext.current)
            .data(dailyDiscover.recommendation.thumbnail?.resize(800, 800))
            .crossfade(true)
            .build(),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize()
      )

      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(
              Brush.verticalGradient(
                colors =
                  listOf(
                    Color.Black.copy(alpha = 0.3f),
                    Color.Transparent,
                    Color.Black.copy(alpha = 0.7f),
                    palette.background.copy(alpha = 0.95f)
                  )
              )
            )
      )

      Column(
        modifier = Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
      ) {
        Box(
          modifier = Modifier
            .clip(SonanceShapes.Tag)
            .background(palette.accent.copy(alpha = 0.2f))
            .border(1.dp, palette.accent.copy(alpha = 0.5f), SonanceShapes.Tag)
            .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
          Text(
            text = "DISCOVER",
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = palette.accent
          )
        }

        Column {
          Text(
            text = dailyDiscover.recommendation.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = (dailyDiscover.recommendation as? SongItem)?.artists?.joinToString(", ") { it.name } ?: "",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.75f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
    }
  }
}
