package vex.sonance.app.ui.screens.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.CoroutineScope
import vex.sonance.app.R
import vex.sonance.app.db.entities.Album
import vex.sonance.app.db.entities.Artist
import vex.sonance.app.db.entities.LocalItem
import vex.sonance.app.db.entities.Playlist
import vex.sonance.app.db.entities.Song
import vex.sonance.app.extensions.togglePlayPause
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.playback.queues.YouTubeQueue
import vex.sonance.app.spotify.SpotifyCuratedShelf
import vex.sonance.app.spotify.models.SpotifyHomeFeedItem
import vex.sonance.app.spotify.models.SpotifyHomeFeedSection
import vex.sonance.app.ui.component.ItemThumbnail
import vex.sonance.app.ui.component.MenuState
import vex.sonance.app.ui.component.OverlayPlayButton
import vex.sonance.app.ui.component.shimmer.ShimmerHost
import vex.sonance.app.ui.menu.AlbumMenu
import vex.sonance.app.ui.menu.ArtistMenu
import vex.sonance.app.ui.menu.SongMenu
import vex.sonance.app.ui.menu.YouTubeAlbumMenu
import vex.sonance.app.ui.menu.YouTubeArtistMenu
import vex.sonance.app.ui.menu.YouTubePlaylistMenu
import vex.sonance.app.ui.menu.YouTubeSongMenu
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.makeTimeString
import vex.sonance.app.viewmodels.DailyDiscoverItem
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.WatchEndpoint
import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.pages.HomePage
import vex.sonance.innertube.pages.MoodAndGenres

internal fun SongItem.toggleOrPlaySong(
  playerConnection: PlayerConnection?,
  currentMediaId: String?,
) {
  playerConnection ?: return
  if (id == currentMediaId) {
    playerConnection.togglePlayPause()
  } else {
    playerConnection.playQueue(
      YouTubeQueue(
        endpoint = WatchEndpoint(videoId = id),
        preloadItem = toMediaMetadata(),
      )
    )
  }
}

internal fun YTItem.openOrToggleFromHome(
  navController: NavController,
  playerConnection: PlayerConnection?,
  currentMediaId: String?,
) {
  when (this) {
    is SongItem -> toggleOrPlaySong(playerConnection, currentMediaId)
    is AlbumItem -> navController.navigate("album/$browseId")
    is ArtistItem -> navController.navigate("artist/$id")
    is PlaylistItem -> navController.navigate("online_playlist/$id")
  }
}

internal fun YTItem.showContextMenu(
  menuState: MenuState,
  navController: NavController,
  coroutineScope: CoroutineScope,
) {
  when (val item = this) {
    is SongItem ->
      menuState.show {
        YouTubeSongMenu(
          song = item,
          navController = navController,
          onDismiss = menuState::dismiss,
        )
      }
    is AlbumItem ->
      menuState.show {
        YouTubeAlbumMenu(
          albumItem = item,
          navController = navController,
          onDismiss = menuState::dismiss,
        )
      }
    is ArtistItem ->
      menuState.show {
        YouTubeArtistMenu(
          artist = item,
          onDismiss = menuState::dismiss,
        )
      }
    is PlaylistItem ->
      menuState.show {
        YouTubePlaylistMenu(
          playlist = item,
          coroutineScope = coroutineScope,
          onDismiss = menuState::dismiss,
        )
      }
  }
}

internal fun LazyListScope.quickPicksDenseSection(
  sectionKey: String,
  title: String,
  eyebrow: String?,
  songs: List<Song>,
  currentSongId: String?,
  isPlaying: Boolean,
  navController: NavController,
  playerConnection: PlayerConnection?,
  menuState: MenuState,
  haptic: HapticFeedback,
) {
  if (songs.isEmpty()) return

  item(key = "${sectionKey}_title", contentType = "home_section_header") {
    StageHomeSectionHeader(
      title = title,
      eyebrow = eyebrow,
      modifier = Modifier.animateItem(),
    )
  }

  item(key = "${sectionKey}_dense_grid", contentType = "home_dense_picks") {
    val gridRows = if (songs.size <= 3) songs.size else 3
    LazyHorizontalGrid(
      rows = GridCells.Fixed(gridRows),
      contentPadding =
        PaddingValues(horizontal = SonanceStageTokens.spacing.screenHorizontal),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxWidth().height((52.dp * gridRows) + (8.dp * (gridRows - 1))).animateItem(),
    ) {
      gridItems(
        items = songs,
        key = { s -> "${sectionKey}_dense_${s.id}" },
        contentType = { "dense_pick_tile" },
      ) { song ->
        HomeCompactTrackStrip(
          title = song.song.title,
          subtitle =
            listOf(
                song.artists.joinToString(", ") { it.name },
                makeTimeString(song.song.duration * 1000L),
              )
              .filter { it.isNotBlank() }
              .joinToString("  "),
          thumbnailUrl = song.thumbnailUrl,
          isActive = song.id == currentSongId,
          isPlaying = isPlaying,
          onClick = {
            playerConnection?.let { conn ->
              if (song.id == currentSongId) {
                conn.togglePlayPause()
              } else {
                conn.playQueue(YouTubeQueue.radio(song.toMediaMetadata()))
              }
            }
          },
          onLongClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            menuState.show {
              SongMenu(
                originalSong = song,
                navController = navController,
                onDismiss = menuState::dismiss,
              )
            }
          },
          modifier = Modifier.width(264.dp),
        )
      }
    }
  }
}

internal fun LazyListScope.localShelfSection(
  sectionKey: String,
  title: String,
  items: List<LocalItem>,
  currentSongId: String?,
  currentAlbumId: String?,
  isPlaying: Boolean,
  navController: NavController,
  playerConnection: PlayerConnection?,
  menuState: MenuState,
  haptic: HapticFeedback,
  scope: CoroutineScope,
  eyebrow: String? = null,
  baseTileWidth: Dp = 122.dp,
  onHeaderClick: (() -> Unit)? = null,
) {
  if (items.isEmpty()) return

  item(key = "${sectionKey}_title", contentType = "home_section_header") {
    StageHomeSectionHeader(
      title = title,
      eyebrow = eyebrow,
      onClick = onHeaderClick,
      modifier = Modifier.animateItem(),
    )
  }

  item(key = "${sectionKey}_row", contentType = "home_local_row") {
    val lazyRowState = rememberLazyListState()
    LazyRow(
      state = lazyRowState,
      flingBehavior = rememberSnapFlingBehavior(lazyRowState),
      contentPadding =
        PaddingValues(horizontal = SonanceStageTokens.spacing.screenHorizontal),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth().animateItem(),
    ) {
      itemsIndexed(
        items = items,
        key = { itemIdx, localItem -> "${sectionKey}_${itemIdx}_${localItem.id}" },
        contentType = { _, _ -> "local_tile" },
      ) { _, item ->
        LocalMediaGridItem(
          item = item,
          currentSongId = currentSongId,
          currentAlbumId = currentAlbumId,
          isPlaying = isPlaying,
          navController = navController,
          playerConnection = playerConnection,
          menuState = menuState,
          haptic = haptic,
          scope = scope,
          tileWidth = baseTileWidth,
        )
      }
    }
  }
}

internal fun LazyListScope.dailyDiscoverShelfSection(
  title: String,
  items: List<DailyDiscoverItem>,
  navController: NavController,
  playerConnection: PlayerConnection?,
  currentSongId: String?,
  eyebrow: String? = null,
) {
  if (items.isEmpty()) return

  item(key = "daily_discover_title", contentType = "home_section_header") {
    StageHomeSectionHeader(
      title = title,
      eyebrow = eyebrow,
      modifier = Modifier.animateItem(),
    )
  }

  item(key = "daily_discover_row", contentType = "home_daily_discover_row") {
    val lazyRowState = rememberLazyListState()
    LazyRow(
      state = lazyRowState,
      flingBehavior = rememberSnapFlingBehavior(lazyRowState),
      contentPadding =
        PaddingValues(horizontal = SonanceStageTokens.spacing.screenHorizontal),
      horizontalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier.fillMaxWidth().animateItem(),
    ) {
      items(
        items = items,
        key = { item -> "daily_${item.seed.id}_${item.recommendation.id}" },
        contentType = { "daily_discover_card" },
      ) { discover ->
        HomeDailyDiscoverCard(
          dailyDiscover = discover,
          navController = navController,
          onClick = {
            discover.recommendation.openOrToggleFromHome(
              navController = navController,
              playerConnection = playerConnection,
              currentMediaId = currentSongId,
            )
          },
        )
      }
    }
  }
}

internal fun LazyListScope.spotifyHomeFeedSections(
  sections: List<SpotifyHomeFeedSection>,
  onItemClick: (SpotifyHomeFeedItem) -> Unit,
) {
  sections.forEachIndexed { sectionIdx, section ->
    val sectionTitle = section.title?.takeIf { it.isNotBlank() } ?: return@forEachIndexed
    if (section.items.isEmpty()) return@forEachIndexed

    item(key = "sp_home_title_${sectionIdx}_${section.sectionUri}", contentType = "home_section_header") {
      StageHomeSectionHeader(
        title = sectionTitle,
        modifier = Modifier.animateItem(),
      )
    }

    if (sectionIdx == 0 && section.items.size >= 3) {
      item(key = "sp_home_bento_${sectionIdx}", contentType = "spotify_bento_cluster") {
        DynamicBentoSpotifyCluster(
          leadItem = section.items.first(),
          sideItems = section.items.drop(1).take(2),
          onItemClick = onItemClick,
          modifier = Modifier.animateItem(),
        )
      }
      val extraItems = section.items.drop(3)
      if (extraItems.isNotEmpty()) {
        item(key = "sp_home_extra_${sectionIdx}", contentType = "home_spotify_row") {
          val lazyRowState = rememberLazyListState()
          LazyRow(
            state = lazyRowState,
            flingBehavior = rememberSnapFlingBehavior(lazyRowState),
            contentPadding =
              PaddingValues(horizontal = SonanceStageTokens.spacing.screenHorizontal),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().animateItem(),
          ) {
            itemsIndexed(
              items = extraItems,
              key = { idx, feedItem -> "sp_home_ext_${sectionIdx}_${idx}_${feedItem.uri}" },
              contentType = { _, _ -> "spotify_feed_card" },
            ) { _, feedItem ->
              SpotifyHomeFeedCard(
                item = feedItem,
                onClick = { onItemClick(feedItem) },
                modifier = Modifier.width(134.dp).height(156.dp),
              )
            }
          }
        }
      }
    } else {
      item(key = "sp_home_row_${sectionIdx}_${section.sectionUri}", contentType = "home_spotify_row") {
        val lazyRowState = rememberLazyListState()
        val (rowWidth, rowHeight) =
          when (sectionIdx % 3) {
            1 -> 156.dp to 172.dp
            2 -> 132.dp to 156.dp
            else -> 144.dp to 164.dp
          }
        LazyRow(
          state = lazyRowState,
          flingBehavior = rememberSnapFlingBehavior(lazyRowState),
          contentPadding =
            PaddingValues(horizontal = SonanceStageTokens.spacing.screenHorizontal),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth().animateItem(),
        ) {
          itemsIndexed(
            items = section.items,
            key = { idx, feedItem -> "sp_home_${sectionIdx}_${idx}_${feedItem.uri}" },
            contentType = { _, _ -> "spotify_feed_card" },
          ) { _, feedItem ->
            SpotifyHomeFeedCard(
              item = feedItem,
              onClick = { onItemClick(feedItem) },
              modifier = Modifier.width(rowWidth).height(rowHeight),
            )
          }
        }
      }
    }
  }
}

internal fun LazyListScope.spotifyRecommendedTracksSection(
  tracks: List<SongItem>,
  currentSongId: String?,
  isPlaying: Boolean,
  playerConnection: PlayerConnection?,
  menuState: MenuState,
  navController: NavController,
  coroutineScope: CoroutineScope,
  haptic: HapticFeedback,
) {
  if (tracks.isEmpty()) return

  item(key = "sp_recs_tracks_title", contentType = "home_section_header") {
    StageHomeSectionHeader(
      title = "Rekomendasi Spotify Untukmu",
      modifier = Modifier.animateItem(),
    )
  }

  item(key = "sp_recs_tracks_grid", contentType = "home_dense_picks") {
    val gridRows = if (tracks.size <= 3) tracks.size else 2
    LazyHorizontalGrid(
      rows = GridCells.Fixed(gridRows),
      contentPadding =
        PaddingValues(horizontal = SonanceStageTokens.spacing.screenHorizontal),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxWidth().height((52.dp * gridRows) + (8.dp * (gridRows - 1))).animateItem(),
    ) {
      gridItems(
        items = tracks.distinctBy { it.id },
        key = { song -> "sp_rec_track_${song.id}" },
        contentType = { "dense_pick_row" },
      ) { song ->
        HomeCompactTrackStrip(
          title = song.title,
          subtitle = song.artists.joinToString(", ") { it.name },
          thumbnailUrl = song.thumbnail,
          isActive = song.id == currentSongId,
          isPlaying = isPlaying,
          onClick = { song.toggleOrPlaySong(playerConnection, currentSongId) },
          onLongClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            song.showContextMenu(
              menuState = menuState,
              navController = navController,
              coroutineScope = coroutineScope,
            )
          },
          modifier = Modifier.width(268.dp),
        )
      }
    }
  }
}

internal fun LazyListScope.spotifyEditorialShelfSection(
  shelves: List<SpotifyCuratedShelf>,
  navController: NavController,
) {
  shelves.forEachIndexed { shelfIdx, shelf ->
    if (shelf.playlists.isEmpty()) return@forEachIndexed
    item(key = "spotify_shelf_title_$shelfIdx", contentType = "home_section_header") {
      StageHomeSectionHeader(
        title = shelf.title,
        modifier = Modifier.animateItem(),
      )
    }
    item(key = "spotify_shelf_row_$shelfIdx", contentType = "home_spotify_row") {
      val lazyRowState = rememberLazyListState()
      val (rowWidth, rowRatio) =
        if (shelfIdx % 2 == 0) 154.dp to 0.95f else 134.dp to 0.82f
      LazyRow(
        state = lazyRowState,
        flingBehavior = rememberSnapFlingBehavior(lazyRowState),
        contentPadding =
          PaddingValues(horizontal = SonanceStageTokens.spacing.screenHorizontal),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().animateItem(),
      ) {
        itemsIndexed(
          items = shelf.playlists,
          key = { itemIdx, playlist -> "sp_${shelfIdx}_${itemIdx}_${playlist.id}" },
          contentType = { _, _ -> "spotify_curated_card" },
        ) { _, playlist ->
          SpotifyCuratedPlaylistItem(
            playlist = playlist,
            tileWidth = rowWidth,
            tileAspectRatio = rowRatio,
            onClick = { navController.navigate(spotifyPlaylistRoute(playlist)) },
          )
        }
      }
    }
  }
}

internal fun LazyListScope.homePageShelfSections(
  sections: List<HomePage.Section>,
  currentSongId: String?,
  currentAlbumId: String?,
  isPlaying: Boolean,
  navController: NavController,
  playerConnection: PlayerConnection?,
  menuState: MenuState,
  haptic: HapticFeedback,
  scope: CoroutineScope,
) {
  sections.forEachIndexed { idx, section ->
    if (section.items.isEmpty()) return@forEachIndexed
    val headerClick: (() -> Unit)? =
      section.endpoint?.let { endpoint ->
        {
          val paramsQuery = endpoint.params?.let { "?params=$it" }.orEmpty()
          navController.navigate("youtube_browse/${endpoint.browseId}$paramsQuery")
        }
      }

    item(key = "yt_home_title_${idx}_${section.title}", contentType = "home_section_header") {
      if (!section.label.isNullOrBlank() || !section.thumbnail.isNullOrBlank()) {
        SeededHomeSectionHeader(
          title = section.title,
          prefixLabel = section.label,
          seedThumbnailUrl = section.thumbnail,
          isCircularThumbnail = false,
          onClick = headerClick,
          modifier = Modifier.animateItem(),
        )
      } else {
        StageHomeSectionHeader(
          title = section.title,
          onClick = headerClick,
          modifier = Modifier.animateItem(),
        )
      }
    }

    item(key = "yt_home_row_${idx}_${section.title}", contentType = "home_editorial_row") {
      val lazyRowState = rememberLazyListState()
      val (rowWidth, rowRatio) =
        when (idx % 3) {
          0 -> 152.dp to 1.0f
          1 -> 134.dp to 0.88f
          else -> 144.dp to 0.94f
        }
      LazyRow(
        state = lazyRowState,
        flingBehavior = rememberSnapFlingBehavior(lazyRowState),
        contentPadding =
          PaddingValues(horizontal = SonanceStageTokens.spacing.screenHorizontal),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().animateItem(),
      ) {
        itemsIndexed(
          items = section.items,
          key = { itemIdx, ytItem -> "yt_home_${idx}_${itemIdx}_${ytItem.id}" },
          contentType = { _, _ -> "yt_editorial_tile" },
        ) { _, item ->
          val isActive =
            when (item) {
              is SongItem -> item.id == currentSongId
              is AlbumItem -> item.id == currentAlbumId
              else -> false
            }
          EditorialOverlayYTItemCard(
            item = item,
            isActive = isActive,
            isPlaying = isPlaying,
            tileWidth = rowWidth,
            tileAspectRatio = rowRatio,
            onClick = {
              item.openOrToggleFromHome(
                navController = navController,
                playerConnection = playerConnection,
                currentMediaId = currentSongId,
              )
            },
            onLongClick = {
              haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              item.showContextMenu(
                menuState = menuState,
                navController = navController,
                coroutineScope = scope,
              )
            },
          )
        }
      }
    }
  }
}

internal fun LazyListScope.similarSeededShelfSection(
  sectionKey: String,
  title: String,
  seedThumbnailUrl: String?,
  isArtistSeed: Boolean,
  items: List<YTItem>,
  currentSongId: String?,
  currentAlbumId: String?,
  isPlaying: Boolean,
  navController: NavController,
  playerConnection: PlayerConnection?,
  menuState: MenuState,
  haptic: HapticFeedback,
  scope: CoroutineScope,
  sectionIndex: Int = 0,
  onHeaderClick: (() -> Unit)? = null,
) {
  if (items.isEmpty()) return

  item(key = "${sectionKey}_title", contentType = "home_section_header") {
    SeededHomeSectionHeader(
      title = title,
      prefixLabel = "Mirip dengan",
      seedThumbnailUrl = seedThumbnailUrl,
      isCircularThumbnail = isArtistSeed,
      onClick = onHeaderClick,
      modifier = Modifier.animateItem(),
    )
  }

  item(key = "${sectionKey}_row", contentType = "home_editorial_row") {
    val lazyRowState = rememberLazyListState()
    val (rowWidth, rowRatio) =
      if (isArtistSeed) {
        if (sectionIndex % 2 == 0) 128.dp to 0.84f else 120.dp to 0.80f
      } else {
        when (sectionIndex % 3) {
          0 -> 150.dp to 1.0f
          1 -> 134.dp to 0.88f
          else -> 142.dp to 0.94f
        }
      }
    LazyRow(
      state = lazyRowState,
      flingBehavior = rememberSnapFlingBehavior(lazyRowState),
      contentPadding =
        PaddingValues(horizontal = SonanceStageTokens.spacing.screenHorizontal),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth().animateItem(),
    ) {
      itemsIndexed(
        items = items,
        key = { itemIdx, ytItem -> "${sectionKey}_${itemIdx}_${ytItem.id}" },
        contentType = { _, _ -> "yt_editorial_tile" },
      ) { _, item ->
        val isActive =
          when (item) {
            is SongItem -> item.id == currentSongId
            is AlbumItem -> item.id == currentAlbumId
            else -> false
          }
        EditorialOverlayYTItemCard(
          item = item,
          isActive = isActive,
          isPlaying = isPlaying,
          tileWidth = rowWidth,
          tileAspectRatio = rowRatio,
          onClick = {
            item.openOrToggleFromHome(
              navController = navController,
              playerConnection = playerConnection,
              currentMediaId = currentSongId,
            )
          },
          onLongClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            item.showContextMenu(
              menuState = menuState,
              navController = navController,
              coroutineScope = scope,
            )
          },
        )
      }
    }
  }
}

internal fun LazyListScope.ytItemsShelfSection(
  sectionKey: String,
  title: String,
  items: List<YTItem>,
  currentSongId: String?,
  currentAlbumId: String?,
  isPlaying: Boolean,
  navController: NavController,
  playerConnection: PlayerConnection?,
  menuState: MenuState,
  haptic: HapticFeedback,
  scope: CoroutineScope,
  eyebrow: String? = null,
  baseTileWidth: Dp = 124.dp,
  onHeaderClick: (() -> Unit)? = null,
) {
  if (items.isEmpty()) return

  item(key = "${sectionKey}_title", contentType = "home_section_header") {
    StageHomeSectionHeader(
      title = title,
      eyebrow = eyebrow,
      onClick = onHeaderClick,
      modifier = Modifier.animateItem(),
    )
  }

  item(key = "${sectionKey}_row", contentType = "home_yt_row") {
    val lazyRowState = rememberLazyListState()
    LazyRow(
      state = lazyRowState,
      flingBehavior = rememberSnapFlingBehavior(lazyRowState),
      contentPadding =
        PaddingValues(horizontal = SonanceStageTokens.spacing.screenHorizontal),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth().animateItem(),
    ) {
      itemsIndexed(
        items = items,
        key = { itemIdx, ytItem -> "${sectionKey}_${itemIdx}_${ytItem.id}" },
        contentType = { _, _ -> "yt_tile" },
      ) { _, item ->
        val isActive =
          when (item) {
            is SongItem -> item.id == currentSongId
            is AlbumItem -> item.id == currentAlbumId
            else -> false
          }
        val subtitle =
          when (item) {
            is SongItem -> item.artists.joinToString(", ") { it.name }
            is AlbumItem -> item.artists?.joinToString(", ") { it.name }.orEmpty()
            is ArtistItem -> "Artis"
            is PlaylistItem -> item.author?.name.orEmpty()
          }
        StageShelfModuleTile(
          title = item.title,
          subtitle = subtitle,
          tileWidth = baseTileWidth,
          aspectRatio = 1f,
          isActive = isActive,
          statusTag = if (isActive && isPlaying) "DIPUTAR" else null,
          onClick = {
            item.openOrToggleFromHome(
              navController = navController,
              playerConnection = playerConnection,
              currentMediaId = currentSongId,
            )
          },
          onLongClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            item.showContextMenu(
              menuState = menuState,
              navController = navController,
              coroutineScope = scope,
            )
          },
          thumbnail = {
            ItemThumbnail(
              thumbnailUrl = item.thumbnail,
              isActive = isActive,
              isPlaying = isPlaying,
              shape =
                if (item is ArtistItem) CircleShape else SonanceStageTokens.shapes.sleeveMirror,
              modifier = Modifier.fillMaxSize(),
            )
            if (item is SongItem && !isActive) {
              OverlayPlayButton(visible = true)
            }
          },
        )
      }
    }
  }
}

internal fun LazyListScope.homeMoodAndGenresSection(
  title: String,
  items: List<MoodAndGenres.Item>,
  onHeaderClick: () -> Unit,
  onItemClick: (MoodAndGenres.Item) -> Unit,
) {
  if (items.isEmpty()) return

  item(key = "home_mood_genres_title", contentType = "home_section_header") {
    StageHomeSectionHeader(
      title = title,
      modifier = Modifier.animateItem(),
      onClick = onHeaderClick,
    )
  }

  item(key = "home_mood_genres_grid", contentType = "home_mood_genres_grid") {
    LazyHorizontalGrid(
      rows = GridCells.Fixed(3),
      contentPadding =
        PaddingValues(horizontal = SonanceStageTokens.spacing.screenHorizontal),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxWidth().height(HomeGenreKeyHeight * 3 + 16.dp).animateItem(),
    ) {
      gridItems(
        items = items,
        key = { item -> "genre_${item.title}_${item.endpoint.browseId}" },
        contentType = { "genre_key" },
      ) { item ->
        StageGenreIndexKey(
          title = item.title,
          onClick = { onItemClick(item) },
          modifier = Modifier.width(148.dp),
        )
      }
    }
  }
}

internal fun LazyListScope.homeLoadingShimmerSection() {
  item(key = "home_shimmer", contentType = "home_shimmer") {
    val colors = SonanceStageTokens.colors
    ShimmerHost(modifier = Modifier.animateItem()) {
      Row(
        modifier =
          Modifier.horizontalScroll(rememberScrollState())
            .padding(horizontal = SonanceStageTokens.spacing.screenHorizontal),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        repeat(3) {
          Box(
            modifier =
              Modifier.width(232.dp)
                .height(172.dp)
                .clip(SonanceStageTokens.shapes.sleeve)
                .background(colors.sleeve)
                .border(1.dp, colors.border, SonanceStageTokens.shapes.sleeve)
          )
        }
      }
    }
  }
}

@Composable
internal fun LocalMediaGridItem(
  item: LocalItem,
  currentSongId: String?,
  currentAlbumId: String?,
  isPlaying: Boolean,
  navController: NavController,
  playerConnection: PlayerConnection?,
  menuState: MenuState,
  haptic: HapticFeedback,
  scope: CoroutineScope,
  tileWidth: Dp = 122.dp,
) {
  when (item) {
    is Song ->
      StageShelfModuleTile(
        title = item.song.title,
        subtitle =
          listOf(
              item.artists.joinToString(", ") { it.name },
              makeTimeString(item.song.duration * 1000L),
            )
            .filter { it.isNotBlank() }
            .joinToString("  "),
        tileWidth = tileWidth,
        aspectRatio = 1f,
        isActive = item.id == currentSongId,
        statusTag = if (item.id == currentSongId && isPlaying) "DIPUTAR" else null,
        onClick = {
          playerConnection?.let { conn ->
            if (item.id == currentSongId) {
              conn.togglePlayPause()
            } else {
              conn.playQueue(YouTubeQueue.radio(item.toMediaMetadata()))
            }
          }
        },
        onLongClick = {
          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
          menuState.show {
            SongMenu(
              originalSong = item,
              navController = navController,
              onDismiss = menuState::dismiss,
            )
          }
        },
        thumbnail = {
          ItemThumbnail(
            thumbnailUrl = item.thumbnailUrl,
            isActive = item.id == currentSongId,
            isPlaying = isPlaying,
            shape = SonanceStageTokens.shapes.sleeveMirror,
            modifier = Modifier.fillMaxSize(),
          )
          if (item.id != currentSongId) {
            OverlayPlayButton(visible = true)
          }
        },
      )

    is Album ->
      StageShelfModuleTile(
        title = item.album.title,
        subtitle =
          item.artists.joinToString { it.name }.ifBlank {
            pluralStringResource(R.plurals.n_song, item.album.songCount, item.album.songCount)
          },
        tileWidth = tileWidth,
        aspectRatio = 1f,
        isActive = item.id == currentAlbumId,
        statusTag = if (item.id == currentAlbumId && isPlaying) "DIPUTAR" else null,
        onClick = { navController.navigate("album/${item.id}") },
        onLongClick = {
          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
          menuState.show {
            AlbumMenu(
              originalAlbum = item,
              navController = navController,
              onDismiss = menuState::dismiss,
            )
          }
        },
        thumbnail = {
          ItemThumbnail(
            thumbnailUrl = item.album.thumbnailUrl,
            isActive = item.id == currentAlbumId,
            isPlaying = isPlaying,
            shape = SonanceStageTokens.shapes.sleeveMirror,
            modifier = Modifier.fillMaxSize(),
          )
        },
      )

    is Artist ->
      StageShelfModuleTile(
        title = item.artist.name,
        subtitle = pluralStringResource(R.plurals.n_song, item.songCount, item.songCount),
        tileWidth = tileWidth,
        aspectRatio = 1f,
        isActive = false,
        statusTag = null,
        onClick = { navController.navigate("artist/${item.id}") },
        onLongClick = {
          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
          menuState.show {
            ArtistMenu(
              originalArtist = item,
              coroutineScope = scope,
              onDismiss = menuState::dismiss,
            )
          }
        },
        thumbnail = {
          ItemThumbnail(
            thumbnailUrl = item.artist.thumbnailUrl,
            isActive = false,
            isPlaying = false,
            shape = CircleShape,
            modifier = Modifier.fillMaxSize(),
          )
        },
      )

    is Playlist ->
      StageShelfModuleTile(
        title = item.playlist.name,
        subtitle = pluralStringResource(R.plurals.n_song, item.songCount, item.songCount),
        tileWidth = tileWidth,
        aspectRatio = 1f,
        isActive = false,
        statusTag = null,
        onClick = { navController.navigate("local_playlist/${item.id}") },
        onLongClick = {
          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
          menuState.show {
            vex.sonance.app.ui.menu.PlaylistMenu(
              playlist = item,
              coroutineScope = scope,
              onDismiss = menuState::dismiss,
            )
          }
        },
        thumbnail = {
          ItemThumbnail(
            thumbnailUrl = item.thumbnails.firstOrNull(),
            isActive = false,
            isPlaying = false,
            shape = SonanceStageTokens.shapes.sleeveMirror,
            modifier = Modifier.fillMaxSize(),
          )
        },
      )
  }
}
