package vex.sonance.app.ui.screens.library

import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import java.text.Collator
import java.util.Locale
import kotlinx.coroutines.launch
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.R
import vex.sonance.app.constants.CONTENT_TYPE_HEADER
import vex.sonance.app.constants.CONTENT_TYPE_PLAYLIST
import vex.sonance.app.constants.GridItemSize
import vex.sonance.app.constants.GridItemsSizeKey
import vex.sonance.app.constants.LibraryViewType
import vex.sonance.app.constants.PlaylistViewTypeKey
import vex.sonance.app.extensions.reversed
import vex.sonance.app.ui.component.LibrarySpotifyPlaylistGridItem
import vex.sonance.app.ui.component.LibrarySpotifyPlaylistListItem
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageLibraryKeycap
import vex.sonance.app.ui.component.rememberLibraryReducedMotion
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.rememberEnumPreference

private val SPOTIFY_GREEN = Color(0xFF1DB954)
private const val SPOTIFY_LIKED_SONGS_COVER =
  "https://misc.scdn.co/liked-songs/liked-songs-640.png"

private enum class SpotifyPlaylistSortType {
  DEFAULT,
  NAME,
  SONG_COUNT,
}

/** Displays connected Spotify profile hub, Liked Songs, and synced Spotify playlists. */
@Composable
fun LibrarySpotifyScreen(
  navController: NavController,
  filterContent: @Composable () -> Unit,
  viewModel: LibrarySpotifyViewModel = hiltViewModel(),
  searchQuery: String = "",
) {
  val colors = SonanceStageTokens.colors
  val uiState by viewModel.uiState.collectAsState()
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val lifecycleOwner = LocalLifecycleOwner.current
  val lazyListState = rememberLazyListState()
  val lazyGridState = rememberLazyGridState()

  var viewType by rememberEnumPreference(PlaylistViewTypeKey, LibraryViewType.GRID)
  val gridItemSize by rememberEnumPreference(GridItemsSizeKey, GridItemSize.BIG)
  var spotifySortType by rememberSaveable { mutableStateOf(SpotifyPlaylistSortType.DEFAULT) }
  var spotifySortDescending by rememberSaveable { mutableStateOf(false) }

  val collator = remember {
    Collator.getInstance(Locale.getDefault()).apply { strength = Collator.PRIMARY }
  }
  val filteredPlaylists =
    remember(uiState.playlists, spotifySortType, spotifySortDescending, searchQuery, collator) {
      val sorted =
        when (spotifySortType) {
          SpotifyPlaylistSortType.DEFAULT -> uiState.playlists
          SpotifyPlaylistSortType.NAME ->
            uiState.playlists.sortedWith(compareBy(collator) { it.name })
          SpotifyPlaylistSortType.SONG_COUNT -> uiState.playlists.sortedBy { it.tracks?.total ?: 0 }
        }.reversed(spotifySortDescending)

      if (searchQuery.isBlank()) sorted
      else sorted.filter { it.name.contains(searchQuery, ignoreCase = true) }
    }

  LibraryScrollToTopEffect(navController, viewType, lazyListState, lazyGridState)

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        viewModel.refresh()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val showLikedSongs =
    searchQuery.isBlank() ||
      "liked songs".contains(searchQuery, ignoreCase = true) ||
      "lagu yang disukai".contains(searchQuery, ignoreCase = true)

  val profileHeaderContent: @Composable () -> Unit = {
    SpotifyProfileHeader(
      accountName = uiState.accountName ?: "Spotify User",
      avatarUrl = uiState.avatarUrl,
      isRefreshing = uiState.isLoading,
      onRefresh = {
        coroutineScope.launch {
          val success = viewModel.refreshAndAwait()
          Toast.makeText(
              context,
              context.getString(
                if (success) R.string.spotify_sync_success else R.string.spotify_sync_failed
              ),
              Toast.LENGTH_SHORT,
            )
            .show()
        }
      },
      modifier =
        Modifier.padding(
          horizontal = SonanceStageTokens.spacing.screenHorizontal,
          vertical = 6.dp,
        ),
    )
  }

  val sortBarContent: @Composable () -> Unit = {
    val totalPlaylists = uiState.playlists.size + 1
    LibrarySortHeaderBar(
      sortType = spotifySortType,
      sortDescending = spotifySortDescending,
      onSortTypeChange = { spotifySortType = it },
      onSortDescendingChange = { spotifySortDescending = it },
      sortTypeText = { it.labelRes() },
      countText = pluralStringResource(R.plurals.n_playlist, totalPlaylists, totalPlaylists),
      viewType = viewType,
      onToggleViewType = {
        viewType =
          if (viewType == LibraryViewType.GRID) LibraryViewType.LIST else LibraryViewType.GRID
      },
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
  }

  val sectionHeaderContent: @Composable () -> Unit = {
    LibrarySectionHeader(
      title = stringResource(R.string.spotify_playlists_title),
      color = colors.inkPrimary,
    )
  }

  val onOpenLikedSongs = { navigateToSpotifyLikedSongs(navController) }
  val onConnectSpotify = { navController.navigate("settings/spotify_import") }
  val isInitialLoading = uiState.isLoading && uiState.playlists.isEmpty()

  Box(modifier = Modifier.fillMaxSize()) {
    when (viewType) {
      LibraryViewType.LIST ->
        LazyColumn(
          state = lazyListState,
          modifier = Modifier.fillMaxSize(),
          contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
        ) {
          item(key = "filter", contentType = CONTENT_TYPE_HEADER) { filterContent() }

          when {
            isInitialLoading -> item(key = "loading") { SpotifyLoadingSkeleton() }
            !uiState.isAuthenticated ->
              item(key = "empty_state") { SpotifyEmptyState(onConnect = onConnectSpotify) }
            else -> {
              item(key = "profile_header", contentType = CONTENT_TYPE_HEADER) {
                profileHeaderContent()
              }
              item(key = "playlists_sort", contentType = CONTENT_TYPE_HEADER) { sortBarContent() }
              item(key = "playlists_header", contentType = CONTENT_TYPE_HEADER) {
                sectionHeaderContent()
              }
              if (showLikedSongs) {
                item(key = "liked_songs", contentType = CONTENT_TYPE_PLAYLIST) {
                  SpotifyLikedSongsListCard(
                    songCount = uiState.likedSongsCount,
                    onClick = onOpenLikedSongs,
                  )
                }
              }
              if (filteredPlaylists.isNotEmpty()) {
                items(
                  items = filteredPlaylists,
                  key = { it.id },
                  contentType = { CONTENT_TYPE_PLAYLIST },
                ) { playlist ->
                  LibrarySpotifyPlaylistListItem(
                    navController = navController,
                    playlist = playlist,
                    showSpotifyBadge = false,
                    modifier = Modifier.animateItem(),
                  )
                }
              } else if (!showLikedSongs && searchQuery.isNotBlank()) {
                item(key = "no_match") {
                  LibrarySearchOrEmptyPlaceholder(
                    searchQuery = searchQuery,
                    emptyIcon = R.drawable.search,
                    emptyTitle = stringResource(R.string.no_results_found),
                    emptySubtitle = searchQuery,
                  )
                }
              }
            }
          }
        }

      LibraryViewType.GRID ->
        LazyVerticalGrid(
          state = lazyGridState,
          columns = GridCells.Adaptive(minSize = libraryGridMinSize(gridItemSize)),
          modifier = Modifier.fillMaxSize(),
          contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
        ) {
          item(
            key = "filter",
            span = { GridItemSpan(maxLineSpan) },
            contentType = CONTENT_TYPE_HEADER,
          ) {
            filterContent()
          }

          when {
            isInitialLoading ->
              item(key = "loading", span = { GridItemSpan(maxLineSpan) }) {
                SpotifyLoadingSkeleton()
              }
            !uiState.isAuthenticated ->
              item(key = "empty_state", span = { GridItemSpan(maxLineSpan) }) {
                SpotifyEmptyState(onConnect = onConnectSpotify)
              }
            else -> {
              item(
                key = "profile_header",
                span = { GridItemSpan(maxLineSpan) },
                contentType = CONTENT_TYPE_HEADER,
              ) {
                profileHeaderContent()
              }
              item(
                key = "playlists_sort",
                span = { GridItemSpan(maxLineSpan) },
                contentType = CONTENT_TYPE_HEADER,
              ) {
                sortBarContent()
              }
              item(
                key = "playlists_header",
                span = { GridItemSpan(maxLineSpan) },
                contentType = CONTENT_TYPE_HEADER,
              ) {
                sectionHeaderContent()
              }
              if (showLikedSongs) {
                item(key = "liked_songs", contentType = CONTENT_TYPE_PLAYLIST) {
                  SpotifyLikedSongsGridCard(
                    songCount = uiState.likedSongsCount,
                    onClick = onOpenLikedSongs,
                  )
                }
              }
              if (filteredPlaylists.isNotEmpty()) {
                items(
                  items = filteredPlaylists,
                  key = { it.id },
                  contentType = { CONTENT_TYPE_PLAYLIST },
                ) { playlist ->
                  LibrarySpotifyPlaylistGridItem(
                    navController = navController,
                    playlist = playlist,
                    showSpotifyBadge = false,
                    modifier = Modifier.animateItem(),
                  )
                }
              } else if (!showLikedSongs && searchQuery.isNotBlank()) {
                item(key = "no_match", span = { GridItemSpan(maxLineSpan) }) {
                  LibrarySearchOrEmptyPlaceholder(
                    searchQuery = searchQuery,
                    emptyIcon = R.drawable.search,
                    emptyTitle = stringResource(R.string.no_results_found),
                    emptySubtitle = searchQuery,
                  )
                }
              }
            }
          }
        }
    }
  }
}

private fun navigateToSpotifyLikedSongs(navController: NavController) {
  val titleEnc = Uri.encode("Liked Songs")
  val coverEnc = Uri.encode(SPOTIFY_LIKED_SONGS_COVER)
  navController.navigate("spotify_playlist/liked?title=$titleEnc&cover=$coverEnc")
}

@Composable
private fun SpotifyLoadingSkeleton() {
  val colors = SonanceStageTokens.colors
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .padding(horizontal = SonanceStageTokens.spacing.screenHorizontal, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    repeat(5) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier =
          Modifier.fillMaxWidth()
            .height(68.dp)
            .clip(SonanceStageTokens.shapes.row)
            .background(colors.sleeve)
            .border(1.dp, colors.border, SonanceStageTokens.shapes.row)
            .padding(horizontal = 12.dp),
      ) {
        Box(
          modifier =
            Modifier.size(48.dp)
              .clip(SonanceStageTokens.shapes.sleeveMirror)
              .background(colors.elevated)
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
          Box(
            modifier =
              Modifier.fillMaxWidth(0.55f)
                .height(12.dp)
                .clip(SonanceStageTokens.shapes.tag)
                .background(colors.elevated)
          )
          Box(
            modifier =
              Modifier.fillMaxWidth(0.32f)
                .height(10.dp)
                .clip(SonanceStageTokens.shapes.tag)
                .background(colors.tray)
          )
        }
      }
    }
  }
}

@Composable
private fun SpotifyLikedSongsListCard(
  songCount: Int?,
  onClick: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val haptics = LocalHapticFeedback.current
  val reducedMotion = rememberLibraryReducedMotion()
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val scale by
    animateFloatAsState(
      targetValue = if (isPressed) 0.975f else if (isHovered) 1.01f else 1f,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "spLikedRowScale",
    )

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .padding(horizontal = SonanceStageTokens.spacing.screenHorizontal, vertical = 4.dp)
        .height(IntrinsicSize.Min)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .then(
          if (isFocused) {
            Modifier.border(2.dp, colors.accent, SonanceStageTokens.shapes.row).padding(2.dp)
          } else {
            Modifier
          }
        )
        .clip(SonanceStageTokens.shapes.row)
        .background(if (isHovered || isPressed) colors.elevated else colors.sleeve)
        .border(
          1.dp,
          if (isHovered) SPOTIFY_GREEN else colors.border,
          SonanceStageTokens.shapes.row,
        )
        .hoverable(interactionSource)
        .focusable(interactionSource = interactionSource)
        .onPreviewKeyEvent { keyEvent ->
          if (
            keyEvent.type == KeyEventType.KeyUp &&
              (keyEvent.key == Key.Enter || keyEvent.key == Key.Spacebar)
          ) {
            onClick()
            true
          } else {
            false
          }
        }
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          role = Role.Button,
        ) {
          haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onClick()
        },
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      SpotifyLikedSongsThumbnail(iconSize = 22.dp, modifier = Modifier.size(52.dp))
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = stringResource(R.string.spotify_liked_songs),
          style = SonanceStageTokens.type.labelStrong,
          color = colors.inkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "TERSEMAT",
            style = SonanceStageTokens.type.microTag,
            color = SPOTIFY_GREEN,
          )
          val countText =
            songCount?.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.n_song, it, it) }
              ?: "Koleksi Spotify"
          Text(
            text = countText,
            style = SonanceStageTokens.type.caption,
            color = colors.inkSecondary,
            maxLines = 1,
          )
        }
      }
      Icon(
        painter = painterResource(R.drawable.arrow_forward),
        contentDescription = null,
        tint = colors.inkSecondary,
        modifier = Modifier.size(16.dp),
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SpotifyLikedSongsGridCard(
  songCount: Int?,
  onClick: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberLibraryReducedMotion()
  val haptics = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val scale by
    animateFloatAsState(
      targetValue =
        when {
          isPressed -> 0.96f
          isHovered -> 1.02f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "spotifyLikedGridScale",
    )

  val borderColor =
    when {
      isFocused -> colors.accent
      isHovered -> SPOTIFY_GREEN
      else -> colors.border
    }

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .padding(6.dp)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .then(
          if (isFocused) {
            Modifier.border(2.dp, colors.accent, SonanceStageTokens.shapes.sleeve).padding(2.dp)
          } else {
            Modifier
          }
        )
        .clip(SonanceStageTokens.shapes.sleeve)
        .background(if (isPressed || isHovered) colors.elevated else colors.sleeve)
        .border(1.dp, borderColor, SonanceStageTokens.shapes.sleeve)
        .hoverable(interactionSource)
        .focusable(interactionSource = interactionSource)
        .onPreviewKeyEvent { keyEvent ->
          if (
            keyEvent.type == KeyEventType.KeyUp &&
              (keyEvent.key == Key.Enter || keyEvent.key == Key.Spacebar)
          ) {
            onClick()
            true
          } else {
            false
          }
        }
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          role = Role.Button,
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
          },
        )
        .padding(10.dp),
  ) {
    SpotifyLikedSongsThumbnail(
      iconSize = 32.dp,
      modifier =
        Modifier.fillMaxWidth()
          .aspectRatio(1f)
          .clip(SonanceStageTokens.shapes.sleeveMirror)
          .border(1.dp, colors.border, SonanceStageTokens.shapes.sleeveMirror),
    )

    Spacer(Modifier.height(8.dp))

    Text(
      text = stringResource(R.string.spotify_liked_songs),
      style = SonanceStageTokens.type.labelStrong,
      color = colors.inkPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier =
        Modifier.fillMaxWidth().then(if (!reducedMotion) Modifier.basicMarquee() else Modifier),
    )

    Spacer(Modifier.height(2.dp))

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = "TERSEMAT",
        style = SonanceStageTokens.type.microTag,
        color = SPOTIFY_GREEN,
      )
      val countText =
        songCount?.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.n_song, it, it) }
          ?: "Koleksi Spotify"
      Text(
        text = countText,
        style = SonanceStageTokens.type.caption,
        color = colors.inkSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun SpotifyLikedSongsThumbnail(
  iconSize: Dp,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  Box(
    modifier =
      modifier
        .clip(SonanceStageTokens.shapes.sleeveMirror)
        .background(colors.tray)
        .border(1.dp, colors.border, SonanceStageTokens.shapes.sleeveMirror),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      painter = painterResource(R.drawable.favorite),
      contentDescription = null,
      tint = colors.accent,
      modifier = Modifier.size(iconSize),
    )
    AsyncImage(
      model = SPOTIFY_LIKED_SONGS_COVER,
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize(),
    )
  }
}

@Composable
private fun SpotifyEmptyState(
  modifier: Modifier = Modifier,
  onConnect: () -> Unit = {},
) {
  val colors = SonanceStageTokens.colors
  Row(
    modifier =
      modifier
        .fillMaxWidth()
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
      modifier = Modifier.fillMaxWidth().padding(20.dp),
      horizontalAlignment = Alignment.Start,
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier =
            Modifier.size(46.dp)
              .clip(CircleShape)
              .background(colors.tray)
              .border(1.dp, colors.border, CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            painter = painterResource(R.drawable.ic_spotify),
            contentDescription = null,
            tint = SPOTIFY_GREEN,
            modifier = Modifier.size(22.dp),
          )
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = stringResource(R.string.spotify_empty_title),
            style = SonanceStageTokens.type.sectionTitle,
            color = colors.inkPrimary,
          )
          Text(
            text = stringResource(R.string.spotify_empty_desc),
            style = SonanceStageTokens.type.body,
            color = colors.inkSecondary,
          )
        }
      }

      StageActionButton(
        label = stringResource(R.string.spotify_connect),
        onClick = onConnect,
        tone = StageButtonTone.Primary,
        fillWidth = true,
      )
    }
  }
}

@Composable
private fun SpotifyProfileHeader(
  accountName: String,
  avatarUrl: String?,
  isRefreshing: Boolean,
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberLibraryReducedMotion()
  val rotation = remember { Animatable(0f) }
  var spinRequested by remember { mutableStateOf(false) }

  LaunchedEffect(isRefreshing, spinRequested) {
    if ((!isRefreshing && !spinRequested) || reducedMotion) return@LaunchedEffect
    while (isRefreshing || spinRequested) {
      spinRequested = false
      rotation.animateTo(
        targetValue = rotation.value + 360f,
        animationSpec = tween(durationMillis = 700, easing = LinearEasing),
      )
    }
    rotation.snapTo(rotation.value % 360f)
  }

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(SonanceStageTokens.shapes.sleeve)
        .background(colors.sleeve)
        .border(1.dp, colors.border, SonanceStageTokens.shapes.sleeve)
        .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.weight(1f),
    ) {
      SpotifyAvatar(avatarUrl = avatarUrl)

      Spacer(modifier = Modifier.width(12.dp))

      Column {
        Text(
          text = accountName,
          style = SonanceStageTokens.type.labelStrong,
          color = colors.inkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(3.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            painter = painterResource(R.drawable.check),
            contentDescription = null,
            tint = SPOTIFY_GREEN,
            modifier = Modifier.size(12.dp),
          )
          Text(
            text = "TERHUBUNG",
            style = SonanceStageTokens.type.microTag,
            color = SPOTIFY_GREEN,
          )
        }
      }
    }

    Box(modifier = Modifier.graphicsLayer { rotationZ = rotation.value }) {
      StageLibraryKeycap(
        iconRes = R.drawable.cached,
        contentDescription = "Segarkan",
        size = 38.dp,
        iconSize = 18.dp,
        isActive = isRefreshing,
        onClick = {
          spinRequested = true
          onRefresh()
        },
      )
    }
  }
}

@Composable
private fun SpotifyAvatar(avatarUrl: String?) {
  val colors = SonanceStageTokens.colors
  if (!avatarUrl.isNullOrBlank()) {
    AsyncImage(
      model = avatarUrl,
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.size(44.dp)
          .clip(CircleShape)
          .border(1.dp, colors.borderStrong, CircleShape),
    )
    return
  }

  Box(
    modifier =
      Modifier.size(44.dp)
        .clip(CircleShape)
        .background(colors.tray)
        .border(1.dp, colors.border, CircleShape),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      painter = painterResource(R.drawable.person),
      contentDescription = null,
      tint = colors.inkSecondary,
      modifier = Modifier.size(20.dp),
    )
  }
}

private fun SpotifyPlaylistSortType.labelRes(): Int =
  when (this) {
    SpotifyPlaylistSortType.DEFAULT -> R.string.default_
    SpotifyPlaylistSortType.NAME -> R.string.sort_by_name
    SpotifyPlaylistSortType.SONG_COUNT -> R.string.sort_by_song_count
  }
