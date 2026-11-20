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
import com.music.innertube.pages.HomePage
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
 * Strips rogue emojis from YouTube Music section titles and mood chips
 * ensuring an anti-slop, clean typographic appearance.
 */
private fun String.cleanSectionTitle(): String {
  val sb = StringBuilder()
  var i = 0
  while (i < this.length) {
    val codePoint = this.codePointAt(i)
    val isEmoji = (codePoint in 0x1F600..0x1F64F) ||
                  (codePoint in 0x1F300..0x1F5FF) ||
                  (codePoint in 0x1F680..0x1F6FF) ||
                  (codePoint in 0x1F1E6..0x1F1FF) ||
                  (codePoint in 0x2600..0x26FF)   ||
                  (codePoint in 0x2700..0x27BF)   ||
                  (codePoint in 0xFE00..0xFE0F)   ||
                  (codePoint in 0x1F900..0x1F9FF) ||
                  (codePoint in 0x1FA70..0x1FAFF) ||
                  (codePoint == 0x200D)
    if (!isEmoji) {
      sb.appendCodePoint(codePoint)
    }
    i += Character.charCount(codePoint)
  }
  return sb.toString().trim()
}

/**
 * Sonance Home Screen
 * Rebuilt from the ground up: clean, tactile, interactive, and anti-slop.
 *
 * Implements:
 * 1. Clean Atmospheric Header with natural time greeting and quick action buttons.
 * 2. Interactive Mood Filter Pills.
 * 3. 2x3 Speed Dial Grid for 1-tap playback of frequently accessed music.
 * 4. Editorial Spotlight Card for daily featured recommendation.
 * 5. Curated horizontal shelves (Keep Listening, Quick Picks, Discoveries, Community Mixes).
 * 6. Completely purged wireframe watermark and pseudo-audiophile telemetry badges.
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

  val speedDialItems by viewModel.speedDialItems.collectAsState()
  val quickPicks by viewModel.quickPicks.collectAsState()
  val heroSongs by viewModel.heroSongs.collectAsState()
  val dailyDiscover by viewModel.dailyDiscover.collectAsState()
  val keepListening by viewModel.keepListening.collectAsState()
  val forgottenFavorites by viewModel.forgottenFavorites.collectAsState()
  val homePage by viewModel.homePage.collectAsState()
  val selectedChip by viewModel.selectedChip.collectAsState()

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
    in 4..10 -> "Selamat Pagi"
    in 11..14 -> "Selamat Siang"
    in 15..18 -> "Selamat Sore"
    else -> "Selamat Malam"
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
    LazyColumn(
      state = listState,
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top)),
      contentPadding = PaddingValues(bottom = MiniPlayerHeight + MiniPlayerBottomSpacing + NavigationBarHeight + 32.dp),
      verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
      // 1. Natural Atmospheric Header
      item(key = "home_header") {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column {
            Text(
              text = greeting,
              style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.5.sp,
                fontSize = 13.sp
              ),
              color = palette.textMedium
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "Sonance",
                style = MaterialTheme.typography.headlineSmall.copy(
                  fontWeight = FontWeight.Bold,
                  fontSize = 26.sp,
                  letterSpacing = (-0.5).sp
                ),
                color = palette.textHigh
              )

              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(6.dp))
                  .background(palette.accent.copy(alpha = 0.12f))
                  .border(0.75.dp, palette.accent.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                  .padding(horizontal = 6.dp, vertical = 2.5.dp)
              ) {
                Text(
                  text = "BETA",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    letterSpacing = 1.2.sp
                  ),
                  color = palette.accent
                )
              }
            }
          }

          IconButton(
            onClick = { navController.navigate("settings") },
            modifier = Modifier
              .size(40.dp)
              .clip(CircleShape)
              .background(palette.card)
              .border(1.dp, palette.border, CircleShape)
          ) {
            Icon(
              painter = painterResource(R.drawable.settings),
              contentDescription = "Pengaturan",
              tint = palette.textHigh,
              modifier = Modifier.size(20.dp)
            )
          }
        }
      }

      // 2. Interactive Mood Pills
      item(key = "home_mood_pills") {
        MoodPillsRow(
          availableChips = homePage?.chips,
          selectedChip = selectedChip,
          onChipClick = { chip -> viewModel.toggleChip(chip) }
        )
      }

      // 3. Speed Dial (2x3 Grid)
      val speedDialList = speedDialItems.take(6)
      if (speedDialList.isNotEmpty()) {
        item(key = "home_speed_dial") {
          SpeedDialSection(
            items = speedDialList,
            isPlaying = isPlaying,
            currentMediaId = mediaMetadata?.id,
            onItemClick = { item ->
              when (item) {
                is SongItem -> {
                  if (item.id == mediaMetadata?.id) {
                    playerConnection.togglePlayPause()
                  } else {
                    playerConnection.playQueue(
                      YouTubeQueue(
                        item.endpoint ?: WatchEndpoint(videoId = item.id),
                        item.toMediaMetadata()
                      )
                    )
                  }
                }
                is AlbumItem -> navController.navigate("album/${item.id}")
                is ArtistItem -> navController.navigate("artist/${item.id}")
                is PlaylistItem -> navController.navigateToPlaylistItem(item)
              }
            },
            onItemLongClick = { item ->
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
        }
      }

      // 4. Editorial Spotlight Hero Card
      val featuredSong: SongItem? = dailyDiscover?.firstOrNull()?.recommendation as? SongItem
        ?: heroSongs.firstOrNull()

      if (featuredSong != null) {
        item(key = "editorial_spotlight_hero") {
          EditorialSpotlightCard(
            song = featuredSong,
            isPlaying = isPlaying,
            isCurrentTrack = mediaMetadata?.id == featuredSong.id,
            onPlayClick = {
              if (featuredSong.id == mediaMetadata?.id) {
                playerConnection.togglePlayPause()
              } else {
                playerConnection.playQueue(
                  YouTubeQueue(
                    featuredSong.endpoint ?: WatchEndpoint(videoId = featuredSong.id),
                    featuredSong.toMediaMetadata()
                  )
                )
              }
            },
            onLongClick = {
              haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              menuState.show {
                YouTubeSongMenu(
                  song = featuredSong,
                  navController = navController,
                  onDismiss = menuState::dismiss
                )
              }
            }
          )
        }
      }

      // 5. Lanjut Dengar (Keep Listening)
      if (keepListening?.isNotEmpty() == true) {
        item(key = "keep_listening_title") {
          NavigationTitle(title = "Lanjut Dengar", modifier = Modifier.animateItem())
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

      // 6. Temuan Harian (Daily Discover)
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

      // 7. Pilihan Cepat (Quick Picks)
      if (quickPicks?.isNotEmpty() == true) {
        item(key = "quick_picks_title") {
          NavigationTitle(title = "Pilihan Cepat", modifier = Modifier.animateItem())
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

      // 8. Favorit & Arsip (Forgotten Favorites)
      if (forgottenFavorites?.isNotEmpty() == true) {
        item(key = "forgotten_favorites_title") {
          NavigationTitle(title = "Favorit & Arsip", modifier = Modifier.animateItem())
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

      // 9. Curated InnerTube Sections
      homePage?.sections?.forEachIndexed { index, section ->
        val items = section.items.distinctBy { it.id }
        if (items.isNotEmpty()) {
          item(key = "innertube_section_title_$index") {
            NavigationTitle(title = section.title.cleanSectionTitle(), modifier = Modifier.animateItem())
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

      // 10. Shimmer Loading State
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

/**
 * Interactive Mood Pills row.
 * Filters YouTube Music home feed dynamically with tactile feedback.
 */
@Composable
private fun MoodPillsRow(
  availableChips: List<HomePage.Chip>?,
  selectedChip: HomePage.Chip?,
  onChipClick: (HomePage.Chip?) -> Unit,
  modifier: Modifier = Modifier
) {
  val palette = LocalSonancePalette.current

  LazyRow(
    modifier = modifier.fillMaxWidth(),
    contentPadding = PaddingValues(horizontal = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    // "Semua" pill (reset / main feed)
    item(key = "mood_chip_all") {
      val isSelected = selectedChip == null
      Box(
        modifier = Modifier
          .clip(CircleShape)
          .background(if (isSelected) palette.accent else palette.card)
          .border(
            1.dp,
            if (isSelected) palette.accent else palette.border,
            CircleShape
          )
          .clickable {
            onChipClick(null)
          }
          .padding(horizontal = 16.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = "Semua",
          style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 12.sp
          ),
          color = if (isSelected) Color.Black else palette.textHigh
        )
      }
    }

    if (!availableChips.isNullOrEmpty()) {
      items(availableChips, key = { it.title }) { chip ->
        val isSelected = chip == selectedChip
        Box(
          modifier = Modifier
            .clip(CircleShape)
            .background(if (isSelected) palette.accent else palette.card)
            .border(
              1.dp,
              if (isSelected) palette.accent else palette.border,
              CircleShape
            )
            .clickable {
              onChipClick(chip)
            }
            .padding(horizontal = 14.dp, vertical = 7.dp),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = chip.title.cleanSectionTitle(),
            style = MaterialTheme.typography.labelMedium.copy(
              fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
              fontSize = 12.sp
            ),
            color = if (isSelected) Color.Black else palette.textHigh
          )
        }
      }
    }
  }
}

/**
 * Speed Dial Grid (2 columns x 3 rows).
 * Provides fast 1-tap playback for frequently accessed items.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SpeedDialSection(
  items: List<YTItem>,
  isPlaying: Boolean,
  currentMediaId: String?,
  onItemClick: (YTItem) -> Unit,
  onItemLongClick: (YTItem) -> Unit,
  modifier: Modifier = Modifier
) {
  val palette = LocalSonancePalette.current

  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    items.chunked(2).forEach { rowItems ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        rowItems.forEach { item ->
          val isThisActive = item.id == currentMediaId
          Box(
            modifier = Modifier
              .weight(1f)
              .height(56.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(if (isThisActive) palette.surface else palette.card)
              .border(
                1.dp,
                if (isThisActive) palette.accent.copy(alpha = 0.5f) else palette.border,
                RoundedCornerShape(8.dp)
              )
              .reactiveTouchLoop(accentColor = palette.accent)
              .combinedClickable(
                onClick = { onItemClick(item) },
                onLongClick = { onItemLongClick(item) }
              )
          ) {
            Row(
              modifier = Modifier.fillMaxSize(),
              verticalAlignment = Alignment.CenterVertically
            ) {
              AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                  .data(item.thumbnail?.resize(200, 200))
                  .crossfade(true)
                  .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .size(56.dp)
                  .clip(RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp))
              )
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium.copy(
                  fontWeight = if (isThisActive) FontWeight.Bold else FontWeight.Medium,
                  fontSize = 12.sp,
                  lineHeight = 15.sp
                ),
                color = if (isThisActive) palette.accent else palette.textHigh,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                  .weight(1f)
                  .padding(end = 8.dp)
              )
              if (isThisActive) {
                Box(
                  modifier = Modifier
                    .padding(end = 8.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(palette.accent)
                )
              }
            }
          }
        }
        if (rowItems.size == 1) {
          Spacer(modifier = Modifier.weight(1f))
        }
      }
    }
  }
}

/**
 * Editorial Spotlight Hero Card.
 * Clean, tactile featured track recommendation without buzzword telemetry.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EditorialSpotlightCard(
  song: SongItem,
  isPlaying: Boolean,
  isCurrentTrack: Boolean,
  onPlayClick: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val palette = LocalSonancePalette.current

  Card(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp)
      .clip(SonanceShapes.Card)
      .border(1.dp, palette.border, SonanceShapes.Card)
      .reactiveTouchLoop(accentColor = palette.accent)
      .combinedClickable(
        onClick = onPlayClick,
        onLongClick = onLongClick
      ),
    shape = SonanceShapes.Card,
    colors = CardDefaults.cardColors(containerColor = palette.card),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(190.dp)
    ) {
      AsyncImage(
        model = ImageRequest.Builder(LocalContext.current)
          .data(song.thumbnail?.resize(1200, 1200))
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
                Color.Black.copy(alpha = 0.25f),
                Color.Black.copy(alpha = 0.5f),
                palette.background.copy(alpha = 0.94f)
              )
            )
          )
      )

      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
      ) {
        Box(
          modifier = Modifier
            .clip(SonanceShapes.Tag)
            .background(Color.Black.copy(alpha = 0.55f))
            .border(1.dp, Color.White.copy(alpha = 0.2f), SonanceShapes.Tag)
            .padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
          Text(
            text = "REKOMENDASI HARI INI",
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White.copy(alpha = 0.9f),
            letterSpacing = 0.5.sp
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.Bottom,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
              text = song.title,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = song.artists.joinToString(", ") { it.name },
              style = MaterialTheme.typography.bodyMedium,
              color = Color.White.copy(alpha = 0.8f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }

          Box(
            modifier = Modifier
              .size(46.dp)
              .clip(CircleShape)
              .background(palette.accent),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              painter = painterResource(
                if (isPlaying && isCurrentTrack) R.drawable.pause else R.drawable.play
              ),
              contentDescription = "Putar",
              tint = Color.Black,
              modifier = Modifier.size(22.dp)
            )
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
