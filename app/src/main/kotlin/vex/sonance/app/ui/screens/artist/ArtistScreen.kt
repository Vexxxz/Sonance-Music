package vex.sonance.app.ui.screens.artist

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEach
import androidx.datastore.preferences.core.edit
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.valentinilk.shimmer.shimmer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalListenTogetherManager
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.artistvideo.ArtistVideo
import vex.sonance.app.canvas.AppleMusicArtistBackgroundProvider
import vex.sonance.app.constants.AppBarHeight
import vex.sonance.app.constants.BlockedArtistsKey
import vex.sonance.app.constants.DataSaverEnabledKey
import vex.sonance.app.constants.HideExplicitKey
import vex.sonance.app.constants.ShowArtistBackgroundVideoKey
import vex.sonance.app.constants.ShowArtistDescriptionKey
import vex.sonance.app.constants.ShowArtistSubscriberCountKey
import vex.sonance.app.constants.ShowArtistVideoKey
import vex.sonance.app.constants.ShowMonthlyListenersKey
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.Album
import vex.sonance.app.db.entities.Artist
import vex.sonance.app.db.entities.ArtistEntity
import vex.sonance.app.db.entities.Song
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.playback.queues.ListQueue
import vex.sonance.app.playback.queues.YouTubeQueue
import vex.sonance.app.ui.component.AlbumGridItem
import vex.sonance.app.ui.component.ExpandableText
import vex.sonance.app.ui.component.HideOnScrollFAB
import vex.sonance.app.ui.component.LinkSegment
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.MenuState
import vex.sonance.app.ui.component.NavigationTitle
import vex.sonance.app.ui.component.SongListItem
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.YouTubeGridItem
import vex.sonance.app.ui.component.YouTubeListItem
import vex.sonance.app.ui.component.shimmer.ButtonPlaceholder
import vex.sonance.app.ui.component.shimmer.ListItemPlaceHolder
import vex.sonance.app.ui.component.shimmer.ShimmerHost
import vex.sonance.app.ui.component.shimmer.TextPlaceholder
import vex.sonance.app.ui.menu.AlbumMenu
import vex.sonance.app.ui.menu.SongMenu
import vex.sonance.app.ui.menu.YouTubeAlbumMenu
import vex.sonance.app.ui.menu.YouTubeArtistMenu
import vex.sonance.app.ui.menu.YouTubePlaylistMenu
import vex.sonance.app.ui.menu.YouTubeSongMenu
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.ui.utils.backToMain
import vex.sonance.app.ui.utils.fadingEdge
import vex.sonance.app.ui.utils.isScrollingUp
import vex.sonance.app.ui.utils.resize
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.listItemShape
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.viewmodels.ArtistViewModel
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.WatchEndpoint
import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.pages.ArtistPage

/**
 * Displays an artist's hero banner, bio, playback actions, and local or remote discography
 * sections.
 */
@OptIn(
  ExperimentalFoundationApi::class,
  ExperimentalMaterial3Api::class,
  ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun ArtistScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  viewModel: ArtistViewModel = hiltViewModel(),
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current
  val coroutineScope = rememberCoroutineScope()
  val playerConnection = LocalPlayerConnection.current ?: return
  val isGuest = LocalListenTogetherManager.current?.isGuestPlaybackRestricted == true

  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
  val artistPage = viewModel.artistPage
  val libraryArtist by viewModel.libraryArtist.collectAsState()
  val librarySongs by viewModel.librarySongs.collectAsState()
  val libraryAlbums by viewModel.libraryAlbums.collectAsState()
  val artistVideoUrl by viewModel.artistVideoUrl.collectAsState()
  val artistVideoSong by viewModel.artistVideoSong.collectAsState()

  val hideExplicit by rememberPreference(key = HideExplicitKey, defaultValue = false)
  val showArtistDescription by
    rememberPreference(key = ShowArtistDescriptionKey, defaultValue = true)
  val showArtistSubscriberCount by
    rememberPreference(key = ShowArtistSubscriberCountKey, defaultValue = true)
  val showMonthlyListeners by rememberPreference(key = ShowMonthlyListenersKey, defaultValue = true)
  val dataSaverEnabled by rememberPreference(key = DataSaverEnabledKey, defaultValue = false)
  val showArtistVideoPref by rememberPreference(key = ShowArtistVideoKey, defaultValue = true)
  val showArtistVideo = !dataSaverEnabled && showArtistVideoPref
  val showArtistBackgroundVideoPref by
    rememberPreference(key = ShowArtistBackgroundVideoKey, defaultValue = true)
  val showArtistBackgroundVideo = !dataSaverEnabled && showArtistBackgroundVideoPref

  val lazyListState = rememberLazyListState()
  val snackbarHostState = remember { SnackbarHostState() }
  var showLocal by rememberSaveable { mutableStateOf(false) }

  val density = LocalDensity.current
  val systemBarsTopPadding = WindowInsets.systemBars.asPaddingValues().calculateTopPadding()
  val headerOffset = with(density) { -(systemBarsTopPadding + AppBarHeight).roundToPx() }
  val transparentAppBar by remember {
    derivedStateOf {
      lazyListState.firstVisibleItemIndex == 0 && lazyListState.firstVisibleItemScrollOffset < 100
    }
  }

  LaunchedEffect(libraryArtist) { showLocal = libraryArtist?.artist?.isLocal == true }

  Box(modifier = Modifier.fillMaxSize().background(SonanceStageTokens.colors.canvas)) {
    ThematicFullPageBackground(
      modifier = Modifier.fillMaxSize(),
      alpha = if (SonanceStageTokens.colors.isDark) 0.06f else 0.05f,
    )

    LazyColumn(
      state = lazyListState,
      contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
    ) {
      if (artistPage == null && !showLocal) {
        item(key = "shimmer") {
          ArtistShimmerPlaceholder(
            headerOffset = headerOffset,
            systemBarsTopPadding = systemBarsTopPadding,
          )
        }
      } else {
        item(key = "header") {
          ArtistHeaderSection(
            artistId = viewModel.artistId,
            artistPage = artistPage,
            libraryArtist = libraryArtist,
            librarySongs = librarySongs,
            artistVideoUrl = artistVideoUrl,
            artistVideoSong = artistVideoSong,
            showLocal = showLocal,
            isGuest = isGuest,
            showArtistDescription = showArtistDescription,
            showArtistSubscriberCount = showArtistSubscriberCount,
            showMonthlyListeners = showMonthlyListeners,
            showArtistVideo = showArtistVideo,
            showArtistBackgroundVideo = showArtistBackgroundVideo,
            headerOffset = headerOffset,
            context = context,
            database = database,
            playerConnection = playerConnection,
            coroutineScope = coroutineScope,
          )
        }

        if (showLocal) {
          artistLocalSections(
            artistId = viewModel.artistId,
            libraryArtist = libraryArtist,
            librarySongs = librarySongs,
            libraryAlbums = libraryAlbums,
            hideExplicit = hideExplicit,
            mediaMetadata = mediaMetadata,
            isPlaying = isPlaying,
            playerConnection = playerConnection,
            menuState = menuState,
            haptic = haptic,
            coroutineScope = coroutineScope,
            navController = navController,
          )
        } else {
          artistRemoteSections(
            artistId = viewModel.artistId,
            artistPage = artistPage,
            mediaMetadata = mediaMetadata,
            isPlaying = isPlaying,
            playerConnection = playerConnection,
            menuState = menuState,
            haptic = haptic,
            coroutineScope = coroutineScope,
            navController = navController,
          )
        }
      }
    }

    val isScrollingUp = lazyListState.isScrollingUp()
    val showLocalFab = librarySongs.isNotEmpty() && libraryArtist?.artist?.isLocal != true

    HideOnScrollFAB(
      visible = showLocalFab,
      lazyListState = lazyListState,
      icon = if (showLocal) R.drawable.language else R.drawable.library_music,
      onClick = {
        showLocal = !showLocal
        if (!showLocal && artistPage == null) viewModel.fetchArtistsFromYTM()
      },
    )

    val canPlayAll =
      !isGuest &&
        ((showLocal && librarySongs.isNotEmpty()) ||
          (!showLocal &&
            artistPage?.sections?.any { (it.items.firstOrNull() as? SongItem)?.album != null } ==
              true))

    if (canPlayAll) {
      ArtistPlayAllFab(
        visible = isScrollingUp,
        showLocalFab = showLocalFab,
        modifier = Modifier.align(Alignment.BottomEnd),
        onClick = {
          playAllArtistSongs(
            showLocal = showLocal,
            libraryArtist = libraryArtist,
            librarySongs = librarySongs,
            artistPage = artistPage,
            playerConnection = playerConnection,
            coroutineScope = coroutineScope,
          )
        },
      )
    }

    SnackbarHost(
      hostState = snackbarHostState,
      modifier =
        Modifier.windowInsetsPadding(LocalPlayerAwareWindowInsets.current)
          .align(Alignment.BottomCenter),
    )
  }

  ArtistTopBar(
    title = artistPage?.artist?.title.orEmpty(),
    transparentAppBar = transparentAppBar,
    shareLink = viewModel.artistPage?.artist?.shareLink,
    navController = navController,
    context = context,
  )
}

@Composable
private fun ArtistShimmerPlaceholder(headerOffset: Int, systemBarsTopPadding: Dp) {
  ShimmerHost(modifier = Modifier.offset { IntOffset(x = 0, y = headerOffset) }) {
    Box(modifier = Modifier.fillMaxWidth().aspectRatio(1.1f)) {
      Spacer(
        modifier =
          Modifier.fillMaxSize()
            .shimmer()
            .background(SonanceStageTokens.colors.tray)
            .fadingEdge(top = systemBarsTopPadding + AppBarHeight, bottom = 200.dp)
      )
    }

    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
      TextPlaceholder(
        height = 36.dp,
        modifier = Modifier.fillMaxWidth(0.7f).padding(bottom = 16.dp),
      )
      Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ButtonPlaceholder(modifier = Modifier.width(120.dp).height(52.dp))
        Spacer(modifier = Modifier.weight(1f))
        Row(
          horizontalArrangement = Arrangement.spacedBy(16.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          ButtonPlaceholder(modifier = Modifier.width(100.dp).height(52.dp))
          Box(
            modifier =
              Modifier.size(52.dp)
                .shimmer()
                .background(SonanceStageTokens.colors.tray, RoundedCornerShape(26.dp))
          )
        }
      }
    }

    repeat(6) { ListItemPlaceHolder() }
  }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ArtistHeaderSection(
  artistId: String,
  artistPage: ArtistPage?,
  libraryArtist: Artist?,
  librarySongs: List<Song>,
  artistVideoUrl: String?,
  artistVideoSong: SongItem?,
  showLocal: Boolean,
  isGuest: Boolean,
  showArtistDescription: Boolean,
  showArtistSubscriberCount: Boolean,
  showMonthlyListeners: Boolean,
  showArtistVideo: Boolean,
  showArtistBackgroundVideo: Boolean,
  headerOffset: Int,
  context: Context,
  database: MusicDatabase,
  playerConnection: PlayerConnection,
  coroutineScope: CoroutineScope,
) {
  val thumbnail = artistPage?.artist?.thumbnail ?: libraryArtist?.artist?.thumbnailUrl
  val artistName = artistPage?.artist?.title ?: libraryArtist?.artist?.name

  var backgroundVideoUrl by remember { mutableStateOf<String?>(null) }
  LaunchedEffect(artistName, showArtistBackgroundVideo) {
    if (artistName != null && showArtistBackgroundVideo) {
      withContext(Dispatchers.IO) {
        backgroundVideoUrl = AppleMusicArtistBackgroundProvider.getByArtistName(artistName)
      }
    }
  }

  val density = LocalDensity.current
  val configuration = LocalConfiguration.current
  val artHeightDp =
    if (configuration.screenWidthDp > 600) 400.dp else configuration.screenWidthDp.dp
  val artHeightPx = with(density) { artHeightDp.toPx() }

  Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
    if (thumbnail != null || backgroundVideoUrl != null) {
      ArtistHeroBackdrop(
        thumbnail = thumbnail,
        backgroundVideoUrl = backgroundVideoUrl,
        showArtistBackgroundVideo = showArtistBackgroundVideo,
        artHeightDp = artHeightDp,
        headerOffset = headerOffset,
      )
    }

    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(
            top =
              if (thumbnail != null) with(density) { ((artHeightPx / 1.2f) - 144).toDp() }
              else 16.dp
          )
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(bottom = 16.dp),
        ) {
          if (showArtistVideo && !(showArtistBackgroundVideo && backgroundVideoUrl != null)) {
            artistVideoUrl?.let { videoUrl ->
              artistPage?.artist?.radioEndpoint?.let { radioEndpoint ->
                Spacer(modifier = Modifier.width(5.dp))
                ArtistVideo(
                  videoUrl = videoUrl,
                  modifier = Modifier.width(45.dp).height(45.dp),
                  onClick = {
                    val endpoint = artistVideoSong?.endpoint ?: radioEndpoint
                    playerConnection.playQueue(YouTubeQueue(endpoint))
                  },
                )
              }
            }
          }

          Spacer(modifier = Modifier.width(5.dp))
          Text(
            text = artistName ?: "Unknown",
            style = SonanceStageTokens.type.stageDisplay,
            color = SonanceStageTokens.colors.inkPrimary,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
        }

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        ) {
          if (showArtistSubscriberCount) {
            artistPage
              ?.subscriberCountText
              ?.takeIf { it.isNotBlank() }
              ?.let { subscribers ->
                ArtistMetricBadge(
                  iconRes = R.drawable.artist_screen,
                  text = "$subscribers ${stringResource(R.string.subscribers)}",
                  containerColor = SonanceStageTokens.colors.tray,
                  contentColor = SonanceStageTokens.colors.inkPrimary,
                )
              }
          }
          if (showMonthlyListeners) {
            artistPage
              ?.monthlyListenerCount
              ?.takeIf { it.isNotBlank() }
              ?.let { monthlyListeners ->
                ArtistMetricBadge(
                  iconRes = R.drawable.graphic_eq,
                  text = "$monthlyListeners ${stringResource(R.string.monthly_listeners)}",
                  containerColor = SonanceStageTokens.colors.accent.copy(alpha = 0.16f),
                  contentColor = SonanceStageTokens.colors.accent,
                )
              }
          }
        }

        if (!showLocal && showArtistDescription && artistPage != null) {
          val description = artistPage.description
          val descriptionRuns = artistPage.descriptionRuns
          if (!description.isNullOrEmpty() || !descriptionRuns.isNullOrEmpty()) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
              Text(
                text = stringResource(R.string.about_artist),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 8.dp),
              )
              ExpandableText(
                text = description.orEmpty(),
                runs =
                  descriptionRuns?.map {
                    LinkSegment(text = it.text, url = it.navigationEndpoint?.urlEndpoint?.url)
                  },
                collapsedMaxLines = 3,
              )
            }
          }
        }

        ArtistActionButtons(
          artistId = artistId,
          artistPage = artistPage,
          libraryArtist = libraryArtist,
          librarySongs = librarySongs,
          showLocal = showLocal,
          isGuest = isGuest,
          context = context,
          database = database,
          playerConnection = playerConnection,
          coroutineScope = coroutineScope,
        )
      }
      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}

@Composable
private fun ArtistHeroBackdrop(
  thumbnail: String?,
  backgroundVideoUrl: String?,
  showArtistBackgroundVideo: Boolean,
  artHeightDp: Dp,
  headerOffset: Int,
) {
  val canvasColor = SonanceStageTokens.colors.canvas
  Box(
    modifier =
      Modifier.fillMaxWidth().height(artHeightDp).offset { IntOffset(x = 0, y = headerOffset) }
  ) {
    // Solid canvas backing prevents background theme line art from bleeding through the artist image.
    Box(modifier = Modifier.fillMaxSize().background(canvasColor)) {
      if (thumbnail != null) {
        AsyncImage(
          model = thumbnail.resize(1200, 1200),
          contentDescription = null,
          modifier = Modifier.fillMaxSize(),
          contentScale = ContentScale.Crop,
        )
      }
      if (backgroundVideoUrl != null && showArtistBackgroundVideo) {
        ArtistVideo(videoUrl = backgroundVideoUrl, modifier = Modifier.fillMaxSize(), onClick = {})
      }
      // Scrim blends only the bottom transition into the page canvas while keeping portrait sharp.
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(
              Brush.verticalGradient(
                0.0f to canvasColor.copy(alpha = 0.14f),
                0.42f to Color.Transparent,
                0.76f to canvasColor.copy(alpha = 0.76f),
                1.0f to canvasColor,
              )
            )
      )
    }
  }
}

@Composable
private fun ArtistMetricBadge(
  iconRes: Int,
  text: String,
  @Suppress("UNUSED_PARAMETER") containerColor: Color,
  @Suppress("UNUSED_PARAMETER") contentColor: Color,
) {
  val colors = SonanceStageTokens.colors
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.clip(SonanceStageTokens.shapes.tag)
        .background(colors.tray.copy(alpha = 0.9f))
        .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.tag)
        .padding(horizontal = 12.dp, vertical = 6.dp),
  ) {
    Icon(
      painter = painterResource(iconRes),
      contentDescription = null,
      modifier = Modifier.size(15.dp),
      tint = colors.accent,
    )
    Spacer(modifier = Modifier.width(6.dp))
    Text(
      text = text,
      style = SonanceStageTokens.type.caption,
      color = colors.inkPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun ArtistActionButtons(
  artistId: String,
  artistPage: ArtistPage?,
  libraryArtist: Artist?,
  librarySongs: List<Song>,
  showLocal: Boolean,
  isGuest: Boolean,
  context: Context,
  database: MusicDatabase,
  playerConnection: PlayerConnection,
  coroutineScope: CoroutineScope,
) {
  val isSubscribed = libraryArtist?.artist?.bookmarkedAt != null
  val blockedArtists by
    context.dataStore.data
      .map { it[BlockedArtistsKey] ?: emptySet() }
      .collectAsState(initial = emptySet())
  val isBlocked = blockedArtists.any { it == artistId || it.startsWith("$artistId||") }

  Column(
    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    StageActionButton(
      label = stringResource(if (isSubscribed) R.string.subscribed else R.string.subscribe),
      onClick = {
        database.transaction {
          val existing = libraryArtist?.artist
          if (existing != null) {
            update(existing.toggleLike())
          } else {
            artistPage?.artist?.let { remoteArtist ->
              insert(
                ArtistEntity(
                    id = remoteArtist.id,
                    name = remoteArtist.title,
                    channelId = remoteArtist.channelId,
                    thumbnailUrl = remoteArtist.thumbnail,
                  )
                  .toggleLike()
              )
            }
          }
        }
      },
      tone = if (isSubscribed) StageButtonTone.Primary else StageButtonTone.Secondary,
      leadingIconRes = if (isSubscribed) R.drawable.subscribed else R.drawable.subscribe,
      fillWidth = true,
      minHeight = 48.dp,
      shape = SonanceStageTokens.shapes.control,
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (!showLocal && !isGuest) {
        artistPage?.artist?.radioEndpoint?.let { radioEndpoint ->
          StageActionButton(
            label = stringResource(R.string.radio),
            onClick = { playerConnection.playQueue(YouTubeQueue(radioEndpoint)) },
            tone = StageButtonTone.Secondary,
            leadingIconRes = R.drawable.radio,
            fillWidth = true,
            minHeight = 46.dp,
            shape = SonanceStageTokens.shapes.sleeve,
            modifier = Modifier.weight(1f),
          )
        }

        artistPage?.artist?.shuffleEndpoint?.let { shuffleEndpoint ->
          StageActionButton(
            label = stringResource(R.string.shuffle),
            onClick = { playerConnection.playQueue(YouTubeQueue(shuffleEndpoint)) },
            tone = StageButtonTone.Secondary,
            leadingIconRes = R.drawable.shuffle,
            fillWidth = true,
            minHeight = 46.dp,
            shape = SonanceStageTokens.shapes.control,
            modifier = Modifier.weight(1f),
          )
        }
      } else if (librarySongs.isNotEmpty() && !isGuest) {
        StageActionButton(
          label = stringResource(R.string.shuffle),
          onClick = {
            val shuffled = librarySongs.shuffled()
            if (shuffled.isNotEmpty()) {
              playerConnection.playQueue(
                ListQueue(
                  title = libraryArtist?.artist?.name ?: "Unknown Artist",
                  items = shuffled.map { it.toMediaItem() },
                )
              )
            }
          },
          tone = StageButtonTone.Secondary,
          leadingIconRes = R.drawable.shuffle,
          fillWidth = true,
          minHeight = 46.dp,
          shape = SonanceStageTokens.shapes.control,
          modifier = Modifier.weight(1f),
        )
      }

      StageActionButton(
        label = if (isBlocked) "Diblokir" else "Blokir",
        onClick = {
          coroutineScope.launch {
            context.dataStore.edit { prefs ->
              val current = prefs[BlockedArtistsKey] ?: emptySet()
              prefs[BlockedArtistsKey] =
                if (isBlocked) {
                  current.filterNot { it == artistId || it.startsWith("$artistId||") }.toSet()
                } else {
                  val name = artistPage?.artist?.title ?: "Unknown Artist"
                  current + "$artistId||$name"
                }
            }
          }
        },
        tone = if (isBlocked) StageButtonTone.Danger else StageButtonTone.Ghost,
        leadingIcon = Icons.Default.Block,
        fillWidth = true,
        minHeight = 46.dp,
        shape = SonanceStageTokens.shapes.sleeveMirror,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
private fun LazyListScope.artistLocalSections(
  artistId: String,
  libraryArtist: Artist?,
  librarySongs: List<Song>,
  libraryAlbums: List<Album>,
  hideExplicit: Boolean,
  mediaMetadata: MediaMetadata?,
  isPlaying: Boolean,
  playerConnection: PlayerConnection,
  menuState: MenuState,
  haptic: HapticFeedback,
  coroutineScope: CoroutineScope,
  navController: NavController,
) {
  if (librarySongs.isNotEmpty()) {
    item(key = "local_songs_title") {
      NavigationTitle(
        title = stringResource(R.string.songs),
        modifier = Modifier.animateItem(),
        onClick = { navController.navigate("artist/$artistId/songs") },
      )
    }

    val filteredSongs =
      if (hideExplicit) librarySongs.filter { !it.song.explicit } else librarySongs
    itemsIndexed(
      items = filteredSongs,
      key = { index, item -> "local_song_${item.id}_$index" },
    ) { index, song ->
      val openSongMenu = {
        menuState.show {
          SongMenu(
            originalSong = song,
            navController = navController,
            onDismiss = menuState::dismiss,
          )
        }
      }

      SongListItem(
        song = song,
        showInLibraryIcon = true,
        isActive = song.id == mediaMetadata?.id,
        isPlaying = isPlaying,
        shape = listItemShape(index, filteredSongs.size),
        trailingContent = {
          IconButton(onClick = openSongMenu) {
            Icon(painter = painterResource(R.drawable.more_vert), contentDescription = null)
          }
        },
        modifier =
          Modifier.fillMaxWidth()
            .combinedClickable(
              onClick = {
                if (song.id == mediaMetadata?.id) {
                  playerConnection.togglePlayPause()
                } else {
                  playerConnection.playQueue(
                    ListQueue(
                      title = libraryArtist?.artist?.name ?: "Unknown Artist",
                      items = librarySongs.map { it.toMediaItem() },
                      startIndex = index,
                    )
                  )
                }
              },
              onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                openSongMenu()
              },
            )
            .animateItem(),
      )
    }
  }

  if (libraryAlbums.isNotEmpty()) {
    item(key = "local_albums_title") {
      NavigationTitle(
        title = stringResource(R.string.albums),
        modifier = Modifier.animateItem(),
        onClick = { navController.navigate("artist/$artistId/albums") },
      )
    }

    item(key = "local_albums_list") {
      val filteredAlbums =
        if (hideExplicit) libraryAlbums.filter { !it.album.explicit } else libraryAlbums
      LazyRow(
        contentPadding =
          WindowInsets.systemBars.only(WindowInsetsSides.Horizontal).asPaddingValues()
      ) {
        itemsIndexed(
          items = filteredAlbums,
          key = { index, album -> "local_album_${album.id}_$index" },
        ) { _, album ->
          AlbumGridItem(
            album = album,
            isActive = mediaMetadata?.album?.id == album.id,
            isPlaying = isPlaying,
            coroutineScope = coroutineScope,
            modifier =
              Modifier.combinedClickable(
                  onClick = { navController.navigate("album/${album.id}") },
                  onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuState.show {
                      AlbumMenu(
                        originalAlbum = album,
                        navController = navController,
                        onDismiss = menuState::dismiss,
                      )
                    }
                  },
                )
                .animateItem(),
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
private fun LazyListScope.artistRemoteSections(
  artistId: String,
  artistPage: ArtistPage?,
  mediaMetadata: MediaMetadata?,
  isPlaying: Boolean,
  playerConnection: PlayerConnection,
  menuState: MenuState,
  haptic: HapticFeedback,
  coroutineScope: CoroutineScope,
  navController: NavController,
) {
  artistPage?.sections?.fastForEach { section ->
    if (section.items.isNotEmpty()) {
      item(key = "section_${section.title}") {
        NavigationTitle(
          title = section.title,
          modifier = Modifier.animateItem(),
          onClick =
            section.moreEndpoint?.let { endpoint ->
              {
                navController.navigate(
                  "artist/$artistId/items?browseId=${endpoint.browseId}?params=${endpoint.params}"
                )
              }
            },
        )
      }
    }

    val distinctItems = section.items.distinctBy { it.id }
    if ((section.items.firstOrNull() as? SongItem)?.album != null) {
      itemsIndexed(items = distinctItems, key = { _, item -> "youtube_song_${item.id}" }) {
        index,
        item ->
        val song = item as SongItem
        val openSongMenu = {
          menuState.show {
            YouTubeSongMenu(
              song = song,
              navController = navController,
              onDismiss = menuState::dismiss,
            )
          }
        }

        YouTubeListItem(
          item = song,
          rank = index + 1,
          isActive = mediaMetadata?.id == song.id,
          isPlaying = isPlaying,
          shape = listItemShape(index, distinctItems.size),
          trailingContent = {
            IconButton(onClick = openSongMenu) {
              Icon(painter = painterResource(R.drawable.more_vert), contentDescription = null)
            }
          },
          modifier =
            Modifier.combinedClickable(
                onClick = {
                  if (song.id == mediaMetadata?.id) {
                    playerConnection.togglePlayPause()
                  } else {
                    playerConnection.playQueue(
                      YouTubeQueue(WatchEndpoint(videoId = song.id), song.toMediaMetadata())
                    )
                  }
                },
                onLongClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  openSongMenu()
                },
              )
              .animateItem(),
        )
      }
    } else {
      item(key = "section_list_${section.title}") {
        LazyRow(
          contentPadding =
            WindowInsets.systemBars.only(WindowInsetsSides.Horizontal).asPaddingValues()
        ) {
          items(items = distinctItems, key = { "youtube_album_${it.id}" }) { item ->
            YouTubeGridItem(
              item = item,
              isActive =
                when (item) {
                  is SongItem -> mediaMetadata?.id == item.id
                  is AlbumItem -> mediaMetadata?.album?.id == item.id
                  else -> false
                },
              isPlaying = isPlaying,
              coroutineScope = coroutineScope,
              thumbnailRatio = 1f,
              modifier =
                Modifier.combinedClickable(
                    onClick = { openArtistYouTubeItem(item, playerConnection, navController) },
                    onLongClick = {
                      haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                      showArtistYouTubeItemMenu(item, menuState, navController, coroutineScope)
                    },
                  )
                  .animateItem(),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ArtistPlayAllFab(
  visible: Boolean,
  showLocalFab: Boolean,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  AnimatedVisibility(
    visible = visible,
    enter = slideInVertically { it * 2 },
    exit = slideOutVertically { it * 2 },
    modifier =
      modifier
        .windowInsetsPadding(
          LocalPlayerAwareWindowInsets.current.only(
            WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
          )
        )
        .padding(end = 16.dp, bottom = if (showLocalFab) 128.dp else 16.dp),
  ) {
    StageKeyButton(
      contentDescription = "Putar semua",
      onClick = onClick,
      size = 56.dp,
      selected = true,
      shape = SonanceStageTokens.shapes.orb,
      containerColor = colors.accent,
      contentColor = colors.onAccent,
    ) {
      Icon(
        painter = painterResource(R.drawable.play),
        contentDescription = "Play All",
        modifier = Modifier.size(26.dp),
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArtistTopBar(
  title: String,
  transparentAppBar: Boolean,
  shareLink: String?,
  navController: NavController,
  context: Context,
) {
  val colors = SonanceStageTokens.colors
  TopAppBar(
    title = {
      if (!transparentAppBar) {
        Text(
          text = title,
          style = SonanceStageTokens.type.stageTitle,
          color = colors.inkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    },
    navigationIcon = {
      StageKeyButton(
        contentDescription = "Kembali",
        onClick = navController::navigateUp,
        size = 40.dp,
        shape = SonanceStageTokens.shapes.orb,
        containerColor = colors.tray.copy(alpha = 0.84f),
        modifier = Modifier.padding(start = 8.dp),
      ) {
        Icon(painter = painterResource(R.drawable.arrow_back), contentDescription = null, modifier = Modifier.size(18.dp))
      }
    },
    actions = {
      StageKeyButton(
        contentDescription = stringResource(R.string.copy_link),
        enabled = !shareLink.isNullOrBlank(),
        size = 40.dp,
        shape = SonanceStageTokens.shapes.orb,
        containerColor = colors.tray.copy(alpha = 0.84f),
        modifier = Modifier.padding(end = 8.dp),
        onClick = {
          shareLink?.let { link ->
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Artist Link", link))
            Toast.makeText(context, R.string.link_copied, Toast.LENGTH_SHORT).show()
          }
        },
      ) {
        Icon(painter = painterResource(R.drawable.link), contentDescription = null, modifier = Modifier.size(18.dp))
      }
    },
    colors =
      if (transparentAppBar) TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
      else TopAppBarDefaults.topAppBarColors(containerColor = colors.tray),
  )
}

private fun openArtistYouTubeItem(
  item: YTItem,
  playerConnection: PlayerConnection,
  navController: NavController,
) {
  when (item) {
    is SongItem ->
      playerConnection.playQueue(
        YouTubeQueue(WatchEndpoint(videoId = item.id), item.toMediaMetadata())
      )
    is AlbumItem -> navController.navigate("album/${item.id}")
    is ArtistItem -> navController.navigate("artist/${item.id}")
    is PlaylistItem -> navController.navigate("online_playlist/${item.id}")
  }
}

private fun showArtistYouTubeItemMenu(
  item: YTItem,
  menuState: MenuState,
  navController: NavController,
  coroutineScope: CoroutineScope,
) {
  menuState.show {
    when (item) {
      is SongItem ->
        YouTubeSongMenu(
          song = item,
          navController = navController,
          onDismiss = menuState::dismiss,
        )
      is AlbumItem ->
        YouTubeAlbumMenu(
          albumItem = item,
          navController = navController,
          onDismiss = menuState::dismiss,
        )
      is ArtistItem -> YouTubeArtistMenu(artist = item, onDismiss = menuState::dismiss)
      is PlaylistItem ->
        YouTubePlaylistMenu(
          playlist = item,
          coroutineScope = coroutineScope,
          onDismiss = menuState::dismiss,
        )
    }
  }
}

private fun playAllArtistSongs(
  showLocal: Boolean,
  libraryArtist: Artist?,
  librarySongs: List<Song>,
  artistPage: ArtistPage?,
  playerConnection: PlayerConnection,
  coroutineScope: CoroutineScope,
) {
  if (showLocal) {
    if (librarySongs.isNotEmpty()) {
      playerConnection.playQueue(
        ListQueue(
          title = libraryArtist?.artist?.name ?: "Unknown Artist",
          items = librarySongs.map { it.toMediaItem() },
        )
      )
    }
    return
  }

  val page = artistPage ?: return
  val songSection = page.sections.find { (it.items.firstOrNull() as? SongItem)?.album != null }
  val moreEndpoint = songSection?.moreEndpoint

  if (moreEndpoint != null) {
    coroutineScope.launch(Dispatchers.IO) {
      val result = YouTube.artistItems(moreEndpoint).getOrNull()
      val items =
        result?.items?.filterIsInstance<SongItem>().orEmpty().ifEmpty {
          songSection.items.filterIsInstance<SongItem>()
        }
      if (items.isNotEmpty()) {
        withContext(Dispatchers.Main) {
          playerConnection.playQueue(
            ListQueue(title = page.artist.title, items = items.map { it.toMediaItem() })
          )
        }
      }
    }
  } else if (songSection != null) {
    val songs = songSection.items.filterIsInstance<SongItem>().map { it.toMediaItem() }
    playerConnection.playQueue(ListQueue(title = page.artist.title, items = songs))
  } else {
    val shuffleEndpoint = page.artist.shuffleEndpoint ?: return
    val endpoint =
      if (shuffleEndpoint.playlistId != null) {
        WatchEndpoint(playlistId = shuffleEndpoint.playlistId, params = null, videoId = null)
      } else {
        shuffleEndpoint
      }
    playerConnection.playQueue(YouTubeQueue(endpoint))
  }
}
