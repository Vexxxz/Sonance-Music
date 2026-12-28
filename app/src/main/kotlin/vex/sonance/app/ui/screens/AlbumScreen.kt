package vex.sonance.app.ui.screens

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEachIndexed
import androidx.compose.ui.util.fastForEachReversed
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import kotlinx.coroutines.CoroutineScope
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalDownloadUtil
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.canvas.CanvasArtwork
import vex.sonance.app.constants.AlbumCanvasEnabledKey
import vex.sonance.app.constants.AppBarHeight
import vex.sonance.app.constants.DataSaverEnabledKey
import vex.sonance.app.constants.HideExplicitKey
import vex.sonance.app.constants.HideVideoSongsKey
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.Album
import vex.sonance.app.db.entities.AlbumWithSongs
import vex.sonance.app.db.entities.Song
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.playback.queues.LocalAlbumRadio
import vex.sonance.app.ui.component.ExpandableText
import vex.sonance.app.ui.component.HeartBurstIcon
import vex.sonance.app.ui.component.LinkSegment
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.MenuState
import vex.sonance.app.ui.component.NavigationTitle
import vex.sonance.app.ui.component.SongListItem
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.StageStatusStrip
import vex.sonance.app.ui.component.YouTubeGridItem
import vex.sonance.app.ui.menu.AlbumMenu
import vex.sonance.app.ui.menu.SelectionSongMenu
import vex.sonance.app.ui.menu.SongMenu
import vex.sonance.app.ui.menu.YouTubeAlbumMenu
import vex.sonance.app.ui.player.CanvasArtworkPlayer
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.ui.utils.backToMain
import vex.sonance.app.utils.listItemShape
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.viewmodels.AlbumViewModel
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.Run

/** Displays album artwork/canvas, metadata, controls, tracklist, and related album shelves. */
@OptIn(
  ExperimentalFoundationApi::class,
  ExperimentalMaterial3Api::class,
  ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun AlbumScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  viewModel: AlbumViewModel = hiltViewModel(),
) {
  val context = LocalContext.current
  val menuState = LocalMenuState.current
  val database = LocalDatabase.current
  val haptic = LocalHapticFeedback.current
  val coroutineScope = rememberCoroutineScope()
  val playerConnection = LocalPlayerConnection.current ?: return

  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
  val playlistId by viewModel.playlistId.collectAsState()
  val albumWithSongs by viewModel.albumWithSongs.collectAsState()
  val isError by viewModel.isError.collectAsState()
  val errorMessage by viewModel.errorMessage.collectAsState()
  val otherVersions by viewModel.otherVersions.collectAsState()
  val releasesForYou by viewModel.releasesForYou.collectAsState()
  val description by viewModel.description.collectAsState()
  val descriptionRuns by viewModel.descriptionRuns.collectAsState()

  val hideExplicit by rememberPreference(key = HideExplicitKey, defaultValue = false)
  val dataSaverEnabled by rememberPreference(key = DataSaverEnabledKey, defaultValue = false)
  val hideVideoSongsPref by rememberPreference(key = HideVideoSongsKey, defaultValue = false)
  val hideVideoSongs = dataSaverEnabled || hideVideoSongsPref
  val albumCanvasEnabledPref by
    rememberPreference(key = AlbumCanvasEnabledKey, defaultValue = false)
  val albumCanvasEnabled = !dataSaverEnabled && albumCanvasEnabledPref

  val canvasArtwork =
    rememberAlbumCanvas(
      albumTitle = albumWithSongs?.album?.title,
      artistName = albumWithSongs?.artists?.firstOrNull()?.name,
      firstSongTitle = albumWithSongs?.songs?.firstOrNull()?.song?.title,
    )

  val filteredSongs =
    remember(albumWithSongs, hideExplicit, hideVideoSongs) {
      albumWithSongs?.songs.orEmpty().filter { song ->
        (!hideExplicit || !song.song.explicit) && (!hideVideoSongs || !song.song.isVideo)
      }
    }

  var inSelectMode by rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
  val selection =
    rememberSaveable(
      saver =
        listSaver<MutableList<String>, String>(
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
  if (inSelectMode) {
    BackHandler(onBack = exitSelectionMode)
  }

  LaunchedEffect(filteredSongs) {
    selection.fastForEachReversed { songId ->
      if (filteredSongs.none { it.id == songId }) {
        selection.remove(songId)
      }
    }
  }

  val downloadUtil = LocalDownloadUtil.current
  var downloadState by remember {
    mutableIntStateOf(androidx.media3.exoplayer.offline.Download.STATE_STOPPED)
  }
  LaunchedEffect(albumWithSongs) {
    val songIds = albumWithSongs?.songs?.map { it.id }
    if (songIds.isNullOrEmpty()) {
      downloadState = androidx.media3.exoplayer.offline.Download.STATE_STOPPED
      return@LaunchedEffect
    }
    downloadUtil.downloads.collect { downloads ->
      downloadState = vex.sonance.app.playback.DownloadUtil.computeDownloadState(songIds, downloads)
    }
  }

  val lazyListState = rememberLazyListState()

  Box(modifier = Modifier.fillMaxSize().background(SonanceStageTokens.colors.canvas)) {
    ThematicFullPageBackground(modifier = Modifier.fillMaxSize())

    LazyColumn(
      state = lazyListState,
      contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
    ) {
      val currentAlbum = albumWithSongs
      if (currentAlbum != null && currentAlbum.songs.isNotEmpty()) {
        item(key = "album_header") {
          AlbumHeaderSection(
            albumWithSongs = currentAlbum,
            albumCanvasEnabled = albumCanvasEnabled,
            canvasArtwork = canvasArtwork,
            description = description,
            descriptionRuns = descriptionRuns,
            isPlaying = isPlaying,
            mediaMetadata = mediaMetadata,
            playlistId = playlistId,
            playerConnection = playerConnection,
            database = database,
            navController = navController,
          )
        }

        if (filteredSongs.isNotEmpty()) {
          albumSongsSection(
            albumWithSongs = currentAlbum,
            filteredSongs = filteredSongs,
            mediaMetadata = mediaMetadata,
            isPlaying = isPlaying,
            inSelectMode = inSelectMode,
            selection = selection,
            playlistId = playlistId,
            playerConnection = playerConnection,
            menuState = menuState,
            haptic = haptic,
            navController = navController,
            onEnterSelectMode = { songId ->
              inSelectMode = true
              selection.add(songId)
            },
          )
        }

        if (otherVersions.isNotEmpty()) {
          albumRelatedRowSection(
            sectionKey = "other_versions",
            title = null,
            titleRes = R.string.other_versions,
            albums = otherVersions,
            mediaMetadata = mediaMetadata,
            isPlaying = isPlaying,
            scope = coroutineScope,
            menuState = menuState,
            haptic = haptic,
            navController = navController,
          )
        }

        if (releasesForYou.isNotEmpty()) {
          albumRelatedRowSection(
            sectionKey = "releases_for_you",
            title = null,
            titleRes = R.string.releases_for_you,
            albums = releasesForYou,
            mediaMetadata = mediaMetadata,
            isPlaying = isPlaying,
            scope = coroutineScope,
            menuState = menuState,
            haptic = haptic,
            navController = navController,
          )
        }

        item(key = "bottom_spacer") { Spacer(Modifier.height(50.dp)) }
      } else {
        item(key = "loading_or_error") {
          AlbumLoadingOrErrorState(
            isError = isError && currentAlbum == null,
            errorMessage = errorMessage,
            onRetry = viewModel::retry,
            modifier = Modifier.fillMaxWidth().fillParentMaxHeight(0.6f).padding(32.dp),
          )
        }
      }
    }

    AlbumTopBar(
      inSelectMode = inSelectMode,
      selection = selection,
      filteredSongs = filteredSongs,
      albumWithSongs = albumWithSongs,
      navController = navController,
      menuState = menuState,
      context = context,
      onExitSelectionMode = exitSelectionMode,
    )
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumHeaderSection(
  albumWithSongs: AlbumWithSongs,
  albumCanvasEnabled: Boolean,
  canvasArtwork: CanvasArtwork?,
  description: String?,
  descriptionRuns: List<Run>?,
  isPlaying: Boolean,
  mediaMetadata: MediaMetadata?,
  playlistId: String,
  playerConnection: PlayerConnection,
  database: MusicDatabase,
  navController: NavController,
) {
  val systemBarsTopPadding = WindowInsets.systemBars.asPaddingValues().calculateTopPadding()
  val density = LocalDensity.current
  val headerOffset = with(density) { -(systemBarsTopPadding + AppBarHeight).roundToPx() }
  val configuration = LocalConfiguration.current
  val artSizeDp = if (configuration.screenWidthDp > 600) 300.dp else configuration.screenWidthDp.dp
  val artSizePx = with(density) { artSizeDp.toPx() }
  val hasExplicitContent = remember(albumWithSongs) { albumWithSongs.album.explicit }

  Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
    Box(modifier = Modifier.matchParentSize().offset { IntOffset(x = 0, y = headerOffset) }) {
      Box(modifier = Modifier.fillMaxSize()) {
        AsyncImage(
          model = albumWithSongs.album.thumbnailUrl,
          contentDescription = null,
          modifier = Modifier.fillMaxSize(),
          contentScale = ContentScale.Crop,
        )

        if (albumCanvasEnabled && canvasArtwork != null) {
          CanvasArtworkPlayer(
            primaryUrl = canvasArtwork.animated,
            fallbackUrl = canvasArtwork.videoUrl,
            isPlaying = true,
            modifier = Modifier.fillMaxSize(),
          )
        }

        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(220.dp)
              .align(Alignment.BottomCenter)
              .background(
                brush =
                  Brush.verticalGradient(
                    colors = listOf(Color.Transparent, SonanceStageTokens.colors.canvas)
                  )
              )
        )
      }
    }

    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(top = with(density) { ((artSizePx / 1.2f) - 144).toDp() })
          .padding(bottom = 24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp).padding(bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        val albumLabel = stringResource(R.string.album_text)
        val albumInfoText =
          remember(albumWithSongs, albumLabel) {
            formatAlbumSummaryLine(albumLabel, albumWithSongs)
          }

        AlbumTitleAndMetadata(
          albumWithSongs = albumWithSongs,
          albumInfoText = albumInfoText,
          hasExplicitContent = hasExplicitContent,
          navController = navController,
        )

        Spacer(Modifier.height(24.dp))

        AlbumActionRow(
          albumWithSongs = albumWithSongs,
          isPlaying = isPlaying,
          mediaMetadata = mediaMetadata,
          playlistId = playlistId,
          playerConnection = playerConnection,
          database = database,
        )
      }

      Spacer(Modifier.height(5.dp))

      AlbumAboutSection(
        albumWithSongs = albumWithSongs,
        description = description,
        descriptionRuns = descriptionRuns,
      )

      if (albumWithSongs.artists.size > 1) {
        Spacer(Modifier.height(16.dp))
        AlbumArtistsByline(albumWithSongs = albumWithSongs, navController = navController)
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumTitleAndMetadata(
  albumWithSongs: AlbumWithSongs,
  albumInfoText: String,
  hasExplicitContent: Boolean,
  navController: NavController,
) {
  val colors = SonanceStageTokens.colors
  val singleArtist = albumWithSongs.artists.singleOrNull()
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = "ALBUM RILISAN",
      style = SonanceStageTokens.type.microTag,
      color = colors.accent,
    )

    if (singleArtist != null) {
      Text(
        text = albumWithSongs.album.title,
        style = SonanceStageTokens.type.stageDisplay,
        color = colors.inkPrimary,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth(),
      )

      Surface(
        shape = SonanceStageTokens.shapes.orb,
        color = colors.tray.copy(alpha = 0.85f),
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.borderStrong),
        modifier =
          Modifier.combinedClickable(
            onClick = { navController.navigate("artist/${singleArtist.id}") }
          ),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
          AsyncImage(
            model = singleArtist.thumbnailUrl,
            contentDescription = null,
            modifier = Modifier.size(24.dp).clip(CircleShape),
            contentScale = ContentScale.Crop,
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = singleArtist.name,
            style = SonanceStageTokens.type.labelStrong,
            color = colors.inkPrimary,
          )
        }
      }
    } else {
      Text(
        text = albumWithSongs.album.title,
        style = SonanceStageTokens.type.stageDisplay,
        color = colors.inkPrimary,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth(),
      )
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        text = albumInfoText,
        style = SonanceStageTokens.type.caption,
        color = colors.inkSecondary,
        textAlign = TextAlign.Center,
      )
      if (hasExplicitContent) {
        AlbumExplicitBadge()
      }
    }
  }
}

@Composable
private fun AlbumExplicitBadge() {
  val colors = SonanceStageTokens.colors
  Text(
    text = " • ",
    style = SonanceStageTokens.type.caption,
    color = colors.inkSecondary,
  )
  Icon(
    painter = painterResource(R.drawable.explicit),
    contentDescription = stringResource(R.string.explicit),
    modifier = Modifier.size(14.dp),
    tint = colors.accent,
  )
  Spacer(Modifier.width(4.dp))
  Text(
    text = stringResource(R.string.explicit),
    style = SonanceStageTokens.type.caption,
    color = colors.inkSecondary,
  )
}

@Composable
private fun AlbumActionRow(
  albumWithSongs: AlbumWithSongs,
  isPlaying: Boolean,
  mediaMetadata: MediaMetadata?,
  playlistId: String,
  playerConnection: PlayerConnection,
  database: MusicDatabase,
) {
  val colors = SonanceStageTokens.colors
  val isCurrentAlbumPlaying = isPlaying && mediaMetadata?.album?.id == albumWithSongs.album.id
  val isLiked = albumWithSongs.album.bookmarkedAt != null

  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    StageKeyButton(
      contentDescription = "Sukai album",
      onClick = { database.query { update(albumWithSongs.album.toggleLike()) } },
      size = 48.dp,
      selected = isLiked,
      shape = SonanceStageTokens.shapes.orb,
    ) {
      HeartBurstIcon(
        isLiked = isLiked,
        iconSize = 22.dp,
      )
    }

    StageActionButton(
      label = stringResource(if (isCurrentAlbumPlaying) R.string.pause else R.string.play),
      onClick = {
        when {
          isCurrentAlbumPlaying -> playerConnection.player.pause()
          mediaMetadata?.album?.id == albumWithSongs.album.id -> playerConnection.player.play()
          else -> {
            playerConnection.service.getAutomix(playlistId)
            playerConnection.playQueue(LocalAlbumRadio(albumWithSongs))
          }
        }
      },
      tone = StageButtonTone.Primary,
      leadingIconRes = if (isCurrentAlbumPlaying) R.drawable.pause else R.drawable.play,
      fillWidth = true,
      minHeight = 48.dp,
      shape = SonanceStageTokens.shapes.orb,
      modifier = Modifier.weight(1f),
    )

    StageKeyButton(
      contentDescription = stringResource(R.string.shuffle_label),
      onClick = {
        playerConnection.service.getAutomix(playlistId)
        playerConnection.playQueue(
          LocalAlbumRadio(albumWithSongs.copy(songs = albumWithSongs.songs.shuffled()))
        )
      },
      size = 48.dp,
      shape = SonanceStageTokens.shapes.orb,
    ) {
      Icon(
        painter = painterResource(R.drawable.shuffle),
        contentDescription = stringResource(R.string.shuffle_label),
        modifier = Modifier.size(20.dp),
        tint = colors.inkPrimary,
      )
    }
  }
}

@Composable
private fun AlbumAboutSection(
  albumWithSongs: AlbumWithSongs,
  description: String?,
  descriptionRuns: List<Run>?,
) {
  val colors = SonanceStageTokens.colors
  val staticDescription =
    remember(albumWithSongs) {
      val yearSuffix = albumWithSongs.album.year?.let { ", released in $it" }.orEmpty()
      val artistsText = albumWithSongs.artists.joinToString { it.name }
      "${albumWithSongs.album.title} is an album by $artistsText$yearSuffix. " +
        "This collection features ${albumWithSongs.songs.size} tracks showcasing their musical artistry."
    }

  Surface(
    shape = SonanceStageTokens.shapes.sleeve,
    color = colors.sleeve,
    border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = stringResource(R.string.about_album).uppercase(),
        style = SonanceStageTokens.type.microTag,
        color = colors.accent,
      )

      ExpandableText(
        text = description ?: staticDescription,
        runs =
          descriptionRuns?.map {
            LinkSegment(text = it.text, url = it.navigationEndpoint?.urlEndpoint?.url)
          },
        collapsedMaxLines = 3,
      )
    }
  }
}

@Composable
private fun AlbumArtistsByline(albumWithSongs: AlbumWithSongs, navController: NavController) {
  val colors = SonanceStageTokens.colors
  Text(
    text =
      buildAnnotatedString {
        append(stringResource(R.string.by_text))
        append(" ")
        albumWithSongs.artists.fastForEachIndexed { index, artist ->
          val link =
            LinkAnnotation.Clickable(artist.id) { navController.navigate("artist/${artist.id}") }
          withLink(link) { append(artist.name) }
          if (index != albumWithSongs.artists.lastIndex) {
            append(", ")
          }
        }
      },
    style = SonanceStageTokens.type.caption,
    color = colors.inkSecondary,
    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
    textAlign = TextAlign.Start,
  )
}

@OptIn(ExperimentalFoundationApi::class)
private fun LazyListScope.albumSongsSection(
  albumWithSongs: AlbumWithSongs,
  filteredSongs: List<Song>,
  mediaMetadata: MediaMetadata?,
  isPlaying: Boolean,
  inSelectMode: Boolean,
  selection: MutableList<String>,
  playlistId: String,
  playerConnection: PlayerConnection,
  menuState: MenuState,
  haptic: HapticFeedback,
  navController: NavController,
  onEnterSelectMode: (String) -> Unit,
) {
  item(key = "songs_title") {
    NavigationTitle(
      title = stringResource(R.string.songs),
      modifier = Modifier.animateItem(),
    )
  }

  itemsIndexed(items = filteredSongs, key = { index, song -> "${index}_${song.id}" }) { index, song ->
    val onCheckedChange: (Boolean) -> Unit = { checked ->
      if (checked) selection.add(song.id) else selection.remove(song.id)
    }

    SongListItem(
      song = song,
      isActive = song.id == mediaMetadata?.id,
      isPlaying = isPlaying,
      showInLibraryIcon = true,
      shape = listItemShape(index, filteredSongs.size),
      trailingContent = {
        if (inSelectMode) {
          Checkbox(checked = song.id in selection, onCheckedChange = onCheckedChange)
        } else {
          IconButton(
            onClick = {
              menuState.show {
                SongMenu(
                  originalSong = song,
                  navController = navController,
                  onDismiss = menuState::dismiss,
                )
              }
            }
          ) {
            Icon(painter = painterResource(R.drawable.more_vert), contentDescription = null)
          }
        }
      },
      modifier =
        Modifier.fillMaxWidth()
          .animateItem()
          .combinedClickable(
            onClick = {
              when {
                inSelectMode -> onCheckedChange(song.id !in selection)
                song.id == mediaMetadata?.id -> playerConnection.togglePlayPause()
                else -> {
                  playerConnection.service.getAutomix(playlistId)
                  playerConnection.playQueue(LocalAlbumRadio(albumWithSongs, startIndex = index))
                }
              }
            },
            onLongClick = {
              if (!inSelectMode) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onEnterSelectMode(song.id)
              }
            },
          ),
    )
  }
}

@OptIn(ExperimentalFoundationApi::class)
private fun LazyListScope.albumRelatedRowSection(
  sectionKey: String,
  title: String?,
  titleRes: Int,
  albums: List<AlbumItem>,
  mediaMetadata: MediaMetadata?,
  isPlaying: Boolean,
  scope: CoroutineScope,
  menuState: MenuState,
  haptic: HapticFeedback,
  navController: NavController,
) {
  item(key = "${sectionKey}_title") {
    NavigationTitle(
      title = title ?: stringResource(titleRes),
      modifier = Modifier.animateItem(),
    )
  }

  item(key = "${sectionKey}_list") {
    LazyRow(
      contentPadding = WindowInsets.systemBars.only(WindowInsetsSides.Horizontal).asPaddingValues()
    ) {
      items(items = albums.distinctBy { it.id }, key = { it.id }) { item ->
        YouTubeGridItem(
          item = item,
          isActive = mediaMetadata?.album?.id == item.id,
          isPlaying = isPlaying,
          coroutineScope = scope,
          modifier =
            Modifier.combinedClickable(
                onClick = { navController.navigate("album/${item.id}") },
                onLongClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  menuState.show {
                    YouTubeAlbumMenu(
                      albumItem = item,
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AlbumLoadingOrErrorState(
  isError: Boolean,
  errorMessage: String?,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  Box(modifier = modifier, contentAlignment = Alignment.Center) {
    if (!isError) {
      ContainedLoadingIndicator()
      return
    }

    Surface(
      shape = SonanceStageTokens.shapes.stageHero,
      color = colors.tray,
      border = androidx.compose.foundation.BorderStroke(1.dp, colors.borderStrong),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Icon(
          painter = painterResource(R.drawable.refresh),
          contentDescription = null,
          modifier = Modifier.size(36.dp),
          tint = colors.error,
        )
        StageStatusStrip(
          message =
            errorMessage
              ?: "Gagal memuat album. Periksa koneksi internet atau coba lagi beberapa saat lagi.",
          isError = true,
        )
        StageActionButton(
          label = stringResource(R.string.retry),
          onClick = onRetry,
          tone = StageButtonTone.Primary,
          minHeight = 42.dp,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlbumTopBar(
  inSelectMode: Boolean,
  selection: MutableList<String>,
  filteredSongs: List<Song>,
  albumWithSongs: AlbumWithSongs?,
  navController: NavController,
  menuState: MenuState,
  context: Context,
  onExitSelectionMode: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  TopAppBar(
    title = {
      if (inSelectMode) {
        Text(
          text = pluralStringResource(R.plurals.n_selected, selection.size, selection.size),
          style = SonanceStageTokens.type.stageTitle,
          color = colors.inkPrimary,
        )
      }
    },
    navigationIcon = {
      if (inSelectMode) {
        StageKeyButton(
          contentDescription = "Tutup mode pilih",
          onClick = onExitSelectionMode,
          size = 40.dp,
          shape = SonanceStageTokens.shapes.orb,
          modifier = Modifier.padding(start = 8.dp),
        ) {
          Icon(painter = painterResource(R.drawable.close), contentDescription = null, modifier = Modifier.size(18.dp))
        }
      } else {
        StageKeyButton(
          contentDescription = "Kembali",
          onClick = { navController.navigateUp() },
          size = 40.dp,
          shape = SonanceStageTokens.shapes.orb,
          containerColor = colors.tray.copy(alpha = 0.84f),
          modifier = Modifier.padding(start = 8.dp),
        ) {
          Icon(painter = painterResource(R.drawable.arrow_back_ios), contentDescription = null, modifier = Modifier.size(17.dp))
        }
      }
    },
    actions = {
      if (inSelectMode) {
        Checkbox(
          checked = selection.size == filteredSongs.size && selection.isNotEmpty(),
          onCheckedChange = {
            if (selection.size == filteredSongs.size) {
              selection.clear()
            } else {
              selection.clear()
              selection.addAll(filteredSongs.map { it.id })
            }
          },
        )
        StageKeyButton(
          contentDescription = stringResource(R.string.more_options),
          enabled = selection.isNotEmpty(),
          disabledReason = if (selection.isEmpty()) "Pilih lagu" else null,
          size = 40.dp,
          shape = SonanceStageTokens.shapes.orb,
          modifier = Modifier.padding(end = 8.dp),
          onClick = {
            menuState.show {
              SelectionSongMenu(
                songSelection = selection.mapNotNull { id -> filteredSongs.find { it.id == id } },
                onDismiss = menuState::dismiss,
                clearAction = onExitSelectionMode,
              )
            }
          },
        ) {
          Icon(painter = painterResource(R.drawable.more_vert), contentDescription = null, modifier = Modifier.size(18.dp))
        }
      } else {
        albumWithSongs?.let { album ->
          Row(
            modifier = Modifier.padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            StageKeyButton(
              contentDescription = stringResource(R.string.share),
              size = 40.dp,
              shape = SonanceStageTokens.shapes.orb,
              containerColor = colors.tray.copy(alpha = 0.84f),
              onClick = {
                val shareIntent =
                  Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(
                      Intent.EXTRA_TEXT,
                      "https://music.youtube.com/playlist?list=${album.album.playlistId}",
                    )
                  }
                context.startActivity(Intent.createChooser(shareIntent, null))
              },
            ) {
              Icon(
                painter = painterResource(R.drawable.ios_share),
                contentDescription = stringResource(R.string.share),
                modifier = Modifier.size(18.dp),
              )
            }

            StageKeyButton(
              contentDescription = stringResource(R.string.more_options),
              size = 40.dp,
              shape = SonanceStageTokens.shapes.orb,
              containerColor = colors.tray.copy(alpha = 0.84f),
              onClick = {
                menuState.show {
                  AlbumMenu(
                    originalAlbum = Album(album.album, album.artists),
                    navController = navController,
                    onDismiss = menuState::dismiss,
                  )
                }
              },
            ) {
              Icon(
                painter = painterResource(R.drawable.more_vert),
                contentDescription = stringResource(R.string.more_options),
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }
    },
    colors =
      TopAppBarDefaults.topAppBarColors(
        containerColor = if (inSelectMode) colors.tray else Color.Transparent
      ),
  )
}

private fun formatAlbumSummaryLine(albumLabel: String, albumWithSongs: AlbumWithSongs): String =
  buildString {
    append(albumLabel)
    albumWithSongs.album.year?.let { append(" • $it") }
    append(" • ${albumWithSongs.songs.size} Tracks")
    val totalDuration = albumWithSongs.songs.sumOf { it.song.duration }
    val hours = totalDuration / 3600
    val minutes = (totalDuration % 3600) / 60
    append(if (hours > 0) " • ${hours}h ${minutes}m" else " • ${minutes}m")
  }
