package vex.sonance.app.ui.screens.podcast

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import vex.sonance.app.ui.theme.SonanceStageTokens
import androidx.media3.ui.PlayerView
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import okhttp3.OkHttpClient
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.playback.ChunkedDataSource
import vex.sonance.app.podcast.PodcastVideoProvider
import vex.sonance.app.podcast.SongVideoKind
import vex.sonance.app.podcast.VideoTrackOption
import vex.sonance.app.utils.InnerTubeXResolver
import vex.sonance.app.utils.PlayerClient
import vex.sonance.app.utils.makeTimeString
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_PODCAST_EPISODE

private val PLAYBACK_SPEEDS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

/**
 * Plays synchronized video for the active podcast/track with seamless audio handover back to the
 * main player.
 */
@Composable
fun PodcastVideoScreen(navController: NavController) {
  val context = LocalContext.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
  val activity = context as? Activity

  val videoId =
    mediaMetadata?.id
      ?: run {
        navController.popBackStack()
        return
      }
  val title = mediaMetadata?.title.orEmpty()
  val author = mediaMetadata?.artists?.firstOrNull()?.name.orEmpty()
  val isPodcastEpisode = mediaMetadata?.musicVideoType == MUSIC_VIDEO_TYPE_PODCAST_EPISODE
  val startPositionMs = remember { playerConnection.player.currentPosition }

  var lastKnownPosition by remember { mutableLongStateOf(startPositionMs) }
  var isVideoReady by remember { mutableStateOf(false) }
  val exoPlayer = remember { ExoPlayer.Builder(context).build().apply { playWhenReady = true } }

  var isPlaying by remember { mutableStateOf(true) }
  var isBuffering by remember { mutableStateOf(true) }
  var currentPosition by remember { mutableLongStateOf(startPositionMs) }
  var duration by remember { mutableLongStateOf(0L) }
  var isLandscapeFullscreen by remember { mutableStateOf(false) }

  var tracks by remember { mutableStateOf<List<VideoTrackOption>>(emptyList()) }
  var selectedTrack by remember { mutableStateOf<VideoTrackOption?>(null) }
  var isLoadingTracks by remember { mutableStateOf(true) }
  var isAudioOnlyFallback by remember { mutableStateOf(false) }
  var resolvedVideoKind by remember { mutableStateOf<SongVideoKind?>(null) }
  var resolvedChannelAuthor by remember { mutableStateOf<String?>(null) }

  var controlsVisible by remember { mutableStateOf(true) }
  var qualityMenuOpen by remember { mutableStateOf(false) }
  var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
  var isScrubbing by remember { mutableStateOf(false) }
  var scrubPosition by remember { mutableLongStateOf(0L) }
  var resizeZoom by remember { mutableStateOf(false) }

  val okHttpClient = remember { createYouTubeMediaOkHttpClient() }

  fun exitVideoPlayer() {
    isLandscapeFullscreen = false
    activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    if (!isAudioOnlyFallback) {
      val exitPos =
        if (exoPlayer.currentPosition > 0) exoPlayer.currentPosition else lastKnownPosition
      val resumeAudio = isPlaying
      playerConnection.player.seekTo(exitPos)
      if (resumeAudio) {
        playerConnection.player.play()
      }
      exoPlayer.stop()
    }
    navController.popBackStack()
  }

  PodcastVideoSystemUiEffects(
    activity = activity,
    isLandscapeFullscreen = isLandscapeFullscreen,
    lastKnownPositionProvider = { lastKnownPosition },
    isPlayingProvider = { isPlaying },
    onRestoreAudio = { pos, shouldPlay ->
      if (!isAudioOnlyFallback) {
        if (pos > 0) playerConnection.player.seekTo(pos)
        if (shouldPlay) playerConnection.player.play()
      }
    },
  )

  BackHandler {
    if (isLandscapeFullscreen) isLandscapeFullscreen = false else exitVideoPlayer()
  }

  DisposableEffect(exoPlayer) {
    val listener =
      object : Player.Listener {
        override fun onRenderedFirstFrame() {
          isVideoReady = true
          if (playerConnection.player.isPlaying) playerConnection.player.pause()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
          isBuffering = playbackState == Player.STATE_BUFFERING
          if (playbackState == Player.STATE_READY) {
            if (exoPlayer.duration > 0) duration = exoPlayer.duration
            if (!isVideoReady) {
              isVideoReady = true
              if (playerConnection.player.isPlaying) playerConnection.player.pause()
            }
          }
        }

        override fun onIsPlayingChanged(playing: Boolean) {
          if (!isAudioOnlyFallback) {
            isPlaying = playing
          }
        }
      }
    exoPlayer.addListener(listener)
    onDispose {
      exoPlayer.removeListener(listener)
      exoPlayer.release()
    }
  }

  LaunchedEffect(exoPlayer, isPlaying, isAudioOnlyFallback) {
    while (isActive) {
      val activePlayer = if (isAudioOnlyFallback) playerConnection.player else exoPlayer
      if (isAudioOnlyFallback) {
        isPlaying = activePlayer.playWhenReady
      }
      if ((activePlayer.isPlaying || isAudioOnlyFallback) && !isScrubbing) {
        val pos = activePlayer.currentPosition
        if (pos >= 0) {
          currentPosition = pos
          lastKnownPosition = pos
        }
        if (activePlayer.duration > 0) duration = activePlayer.duration
      }
      delay(250)
    }
  }

  LaunchedEffect(controlsVisible, isPlaying, qualityMenuOpen, isScrubbing) {
    if (controlsVisible && isPlaying && !qualityMenuOpen && !isScrubbing) {
      delay(3500)
      controlsVisible = false
    }
  }

  LaunchedEffect(videoId) {
    isLoadingTracks = true
    isVideoReady = false
    isBuffering = true
    isAudioOnlyFallback = false
    resolvedVideoKind = null
    resolvedChannelAuthor = null
    tracks = emptyList()
    selectedTrack = null
    exoPlayer.stop()

    val resolved =
      PodcastVideoProvider.resolveSongVideo(
        videoId = videoId,
        title = title,
        artists = mediaMetadata?.artists.orEmpty(),
        durationSec = mediaMetadata?.duration?.toLong()?.takeIf { it > 0L },
        isPodcastEpisode = isPodcastEpisode,
      )
    resolvedVideoKind = resolved.kind
    resolvedChannelAuthor = resolved.channelAuthor
    isAudioOnlyFallback = resolved.isAudioOnlyFallback && !isPodcastEpisode
    tracks = resolved.tracks
    isLoadingTracks = false

    val defaultTrack =
      resolved.tracks.firstOrNull { it.height == 720 }
        ?: resolved.tracks.firstOrNull { it.height == 1080 }
        ?: resolved.tracks.firstOrNull()
    selectedTrack = defaultTrack

    if (defaultTrack != null) {
      exoPlayer.setMediaSource(buildPodcastMediaSource(context, defaultTrack, okHttpClient))
      exoPlayer.prepare()
      val currentAudioPos = playerConnection.player.currentPosition
      if (currentAudioPos > 0) exoPlayer.seekTo(currentAudioPos)
      exoPlayer.play()
    } else if (isAudioOnlyFallback) {
      isBuffering = false
      isPlaying = playerConnection.player.playWhenReady
      if (playerConnection.player.duration > 0) {
        duration = playerConnection.player.duration
      }
    }
  }

  val videoAlpha by
    animateFloatAsState(
      targetValue = if (isVideoReady) 1f else 0f,
      animationSpec = tween(durationMillis = 350),
      label = "videoFadeIn",
    )

  Box(
    modifier =
      Modifier.fillMaxSize().background(Color.Black).clickable(
        indication = null,
        interactionSource = remember { MutableInteractionSource() },
      ) {
        controlsVisible = !controlsVisible
      }
  ) {
    // Blurred thumbnail acts as a smooth placeholder until the first video frame renders.
    AsyncImage(
      model = mediaMetadata?.thumbnailUrl,
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize().blur(24.dp),
    )
    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))

    if (!isAudioOnlyFallback) {
      PodcastVideoPlayerSurface(
        exoPlayer = exoPlayer,
        resizeZoom = resizeZoom,
        modifier = Modifier.fillMaxSize().alpha(videoAlpha),
      )
    } else {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize().padding(32.dp),
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          AsyncImage(
            model = mediaMetadata?.thumbnailUrl,
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier =
              Modifier.size(250.dp)
                .clip(RoundedCornerShape(18.dp))
                .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(18.dp)),
          )
          Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
          ) {
            Text(
              text = "Audio",
              color = Color.White.copy(alpha = 0.9f),
              style =
                SonanceStageTokens.type.microTag.copy(
                  fontWeight = FontWeight.SemiBold,
                  fontSize = 11.sp,
                ),
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            )
          }
        }
      }
    }

    if (!isLoadingTracks && tracks.isEmpty() && !isAudioOnlyFallback) {
      PodcastVideoUnavailableOverlay(
        modifier = Modifier.align(Alignment.Center).padding(24.dp),
        onReturnToSong = ::exitVideoPlayer,
      )
    } else if (!isAudioOnlyFallback && (!isVideoReady || isBuffering)) {
      CircularProgressIndicator(
        modifier = Modifier.size(52.dp).align(Alignment.Center),
        color = Color.White,
        strokeWidth = 3.dp,
      )
    }

    val headerAuthor =
      buildString {
        val baseAuthor = resolvedChannelAuthor?.takeIf { it.isNotBlank() } ?: author
        append(baseAuthor)
        val badgeLabel = resolvedVideoKind?.takeIf { !isPodcastEpisode }?.label
        if (!badgeLabel.isNullOrBlank()) {
          if (isNotEmpty()) append(" · ")
          append(badgeLabel)
        }
      }

    AnimatedVisibility(
      visible = controlsVisible,
      enter = fadeIn(tween(250)),
      exit = fadeOut(tween(250)),
      modifier = Modifier.fillMaxSize(),
    ) {
      PodcastVideoControlsOverlay(
        title = title,
        author = headerAuthor,
        isPlaying = isPlaying,
        isLandscapeFullscreen = isLandscapeFullscreen,
        resizeZoom = resizeZoom,
        playbackSpeed = playbackSpeed,
        tracks = tracks,
        selectedTrack = selectedTrack,
        qualityMenuOpen = qualityMenuOpen,
        currentPosition = currentPosition,
        scrubPosition = scrubPosition,
        isScrubbing = isScrubbing,
        duration = duration,
        onExitVideo = ::exitVideoPlayer,
        onToggleResize = { resizeZoom = !resizeZoom },
        onCycleSpeed = {
          val nextIndex = (PLAYBACK_SPEEDS.indexOf(playbackSpeed) + 1) % PLAYBACK_SPEEDS.size
          playbackSpeed = PLAYBACK_SPEEDS[nextIndex]
          val targetPlayer = if (isAudioOnlyFallback) playerConnection.player else exoPlayer
          targetPlayer.setPlaybackSpeed(playbackSpeed)
        },
        onToggleQualityMenu = { qualityMenuOpen = it },
        onSelectTrack = { track ->
          selectedTrack = track
          qualityMenuOpen = false
          val currentPos = exoPlayer.currentPosition
          exoPlayer.setMediaSource(buildPodcastMediaSource(context, track, okHttpClient))
          exoPlayer.prepare()
          if (currentPos > 0) exoPlayer.seekTo(currentPos)
          exoPlayer.play()
        },
        onToggleFullscreen = { isLandscapeFullscreen = !isLandscapeFullscreen },
        onSeekDelta = { deltaMs ->
          val targetPlayer = if (isAudioOnlyFallback) playerConnection.player else exoPlayer
          val target =
            (targetPlayer.currentPosition + deltaMs).coerceIn(0L, duration.coerceAtLeast(0L))
          targetPlayer.seekTo(target)
          currentPosition = target
          lastKnownPosition = target
        },
        onTogglePlayPause = {
          val targetPlayer = if (isAudioOnlyFallback) playerConnection.player else exoPlayer
          if (targetPlayer.playWhenReady || targetPlayer.isPlaying) {
            targetPlayer.pause()
            isPlaying = false
          } else {
            targetPlayer.play()
            isPlaying = true
          }
        },
        onScrubChange = { fraction ->
          isScrubbing = true
          scrubPosition = (fraction * duration).toLong()
        },
        onScrubFinished = {
          val targetPlayer = if (isAudioOnlyFallback) playerConnection.player else exoPlayer
          targetPlayer.seekTo(scrubPosition)
          currentPosition = scrubPosition
          lastKnownPosition = scrubPosition
          isScrubbing = false
        },
      )
    }
  }
}

@Composable
private fun PodcastVideoSystemUiEffects(
  activity: Activity?,
  isLandscapeFullscreen: Boolean,
  lastKnownPositionProvider: () -> Long,
  isPlayingProvider: () -> Boolean,
  onRestoreAudio: (Long, Boolean) -> Unit,
) {
  DisposableEffect(isLandscapeFullscreen) {
    activity?.requestedOrientation =
      if (isLandscapeFullscreen) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
      else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT

    val window = activity?.window
    val controller = window?.let { WindowInsetsControllerCompat(it, it.decorView) }
    if (window != null && controller != null) {
      window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
      if (isLandscapeFullscreen) {
        controller.systemBarsBehavior =
          WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
      } else {
        controller.show(WindowInsetsCompat.Type.systemBars())
      }
    }

    onDispose {
      if (window != null && !isLandscapeFullscreen) {
        controller?.show(WindowInsetsCompat.Type.systemBars())
      }
    }
  }

  DisposableEffect(Unit) {
    val window = activity?.window
    val controller = window?.let { WindowInsetsControllerCompat(it, it.decorView) }
    onDispose {
      activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
      if (window != null) {
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        controller?.show(WindowInsetsCompat.Type.systemBars())
      }
      onRestoreAudio(lastKnownPositionProvider(), isPlayingProvider())
    }
  }
}

@Composable
private fun PodcastVideoPlayerSurface(
  exoPlayer: ExoPlayer,
  resizeZoom: Boolean,
  modifier: Modifier = Modifier,
) {
  AndroidView(
    factory = { viewContext ->
      PlayerView(viewContext).apply {
        layoutParams = ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT)
        useController = false
        player = exoPlayer
        setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
        resizeMode =
          if (resizeZoom) AspectRatioFrameLayout.RESIZE_MODE_ZOOM
          else AspectRatioFrameLayout.RESIZE_MODE_FIT
        setBackgroundColor(android.graphics.Color.TRANSPARENT)
      }
    },
    update = { playerView ->
      playerView.player = exoPlayer
      playerView.resizeMode =
        if (resizeZoom) AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        else AspectRatioFrameLayout.RESIZE_MODE_FIT
    },
    modifier = modifier,
  )
}

@Composable
private fun PodcastVideoUnavailableOverlay(
  modifier: Modifier = Modifier,
  onReturnToSong: () -> Unit,
) {
  Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      text = "Video unavailable for this track",
      color = Color.White,
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.SemiBold,
    )
    Spacer(Modifier.height(16.dp))
    Surface(
      onClick = onReturnToSong,
      shape = CircleShape,
      color = Color.White.copy(alpha = 0.2f),
      border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
    ) {
      Text(
        text = "Return to Song",
        color = Color.White,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
        style = MaterialTheme.typography.labelLarge,
      )
    }
  }
}

@Composable
private fun PodcastVideoControlsOverlay(
  title: String,
  author: String,
  isPlaying: Boolean,
  isLandscapeFullscreen: Boolean,
  resizeZoom: Boolean,
  playbackSpeed: Float,
  tracks: List<VideoTrackOption>,
  selectedTrack: VideoTrackOption?,
  qualityMenuOpen: Boolean,
  currentPosition: Long,
  scrubPosition: Long,
  isScrubbing: Boolean,
  duration: Long,
  onExitVideo: () -> Unit,
  onToggleResize: () -> Unit,
  onCycleSpeed: () -> Unit,
  onToggleQualityMenu: (Boolean) -> Unit,
  onSelectTrack: (VideoTrackOption) -> Unit,
  onToggleFullscreen: () -> Unit,
  onSeekDelta: (Long) -> Unit,
  onTogglePlayPause: () -> Unit,
  onScrubChange: (Float) -> Unit,
  onScrubFinished: () -> Unit,
) {
  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(
          Brush.verticalGradient(
            0.0f to Color.Black.copy(alpha = 0.70f),
            0.2f to Color.Black.copy(alpha = 0.25f),
            0.7f to Color.Black.copy(alpha = 0.25f),
            1.0f to Color.Black.copy(alpha = 0.85f),
          )
        )
        .then(
          if (!isLandscapeFullscreen) Modifier.statusBarsPadding().navigationBarsPadding()
          else Modifier
        )
        .padding(horizontal = if (isLandscapeFullscreen) 24.dp else 16.dp, vertical = 14.dp)
  ) {
    PodcastTopControlsBar(
      title = title,
      author = author,
      isLandscapeFullscreen = isLandscapeFullscreen,
      resizeZoom = resizeZoom,
      playbackSpeed = playbackSpeed,
      tracks = tracks,
      selectedTrack = selectedTrack,
      qualityMenuOpen = qualityMenuOpen,
      onExitVideo = onExitVideo,
      onToggleResize = onToggleResize,
      onCycleSpeed = onCycleSpeed,
      onToggleQualityMenu = onToggleQualityMenu,
      onSelectTrack = onSelectTrack,
      onToggleFullscreen = onToggleFullscreen,
      modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
    )

    PodcastCenterPlaybackControls(
      isPlaying = isPlaying,
      isLandscapeFullscreen = isLandscapeFullscreen,
      onSeekDelta = onSeekDelta,
      onTogglePlayPause = onTogglePlayPause,
      modifier = Modifier.align(Alignment.Center),
    )

    PodcastBottomSeekControls(
      isLandscapeFullscreen = isLandscapeFullscreen,
      resizeZoom = resizeZoom,
      playbackSpeed = playbackSpeed,
      tracks = tracks,
      selectedTrack = selectedTrack,
      qualityMenuOpen = qualityMenuOpen,
      displayPos = if (isScrubbing) scrubPosition else currentPosition,
      duration = duration,
      onToggleResize = onToggleResize,
      onCycleSpeed = onCycleSpeed,
      onToggleQualityMenu = onToggleQualityMenu,
      onSelectTrack = onSelectTrack,
      onToggleFullscreen = onToggleFullscreen,
      onScrubChange = onScrubChange,
      onScrubFinished = onScrubFinished,
      modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter),
    )
  }
}

@Composable
private fun PodcastTopControlsBar(
  title: String,
  author: String,
  isLandscapeFullscreen: Boolean,
  resizeZoom: Boolean,
  playbackSpeed: Float,
  tracks: List<VideoTrackOption>,
  selectedTrack: VideoTrackOption?,
  qualityMenuOpen: Boolean,
  onExitVideo: () -> Unit,
  onToggleResize: () -> Unit,
  onCycleSpeed: () -> Unit,
  onToggleQualityMenu: (Boolean) -> Unit,
  onSelectTrack: (VideoTrackOption) -> Unit,
  onToggleFullscreen: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
      IconButton(
        onClick = onExitVideo,
        modifier = Modifier.size(40.dp).background(Color.Black.copy(alpha = 0.45f), CircleShape),
      ) {
        Icon(
          painter = painterResource(R.drawable.arrow_back),
          contentDescription = "Back",
          tint = Color.White,
          modifier = Modifier.size(22.dp),
        )
      }

      Spacer(Modifier.width(12.dp))

      Column(modifier = Modifier.weight(1f, fill = false)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (author.isNotBlank()) {
          Text(
            text = author,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.75f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    Spacer(Modifier.width(10.dp))

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      SongVideoModePill(onSwitchToSong = onExitVideo)
      if (isLandscapeFullscreen) {
        if (tracks.isNotEmpty()) {
          VideoOptionPill(label = if (resizeZoom) "FILL" else "FIT", onClick = onToggleResize)
        }
        VideoOptionPill(label = "${playbackSpeed}x", onClick = onCycleSpeed)
        if (tracks.isNotEmpty()) {
          VideoQualitySelector(
            tracks = tracks,
            selectedTrack = selectedTrack,
            expanded = qualityMenuOpen,
            onToggleMenu = onToggleQualityMenu,
            onSelectTrack = onSelectTrack,
          )
        }
        VideoFullscreenButton(
          isLandscapeFullscreen = true,
          onClick = onToggleFullscreen,
        )
      }
    }
  }
}

@Composable
private fun SongVideoModePill(onSwitchToSong: () -> Unit) {
  Surface(
    shape = CircleShape,
    color = Color.Black.copy(alpha = 0.45f),
    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(2.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.clip(CircleShape)
            .clickable(onClick = onSwitchToSong)
            .padding(horizontal = 10.dp, vertical = 5.dp),
      ) {
        Icon(
          painter = painterResource(R.drawable.music_note),
          contentDescription = null,
          tint = Color.White.copy(alpha = 0.75f),
          modifier = Modifier.size(13.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
          text = "Song",
          color = Color.White.copy(alpha = 0.8f),
          style =
            MaterialTheme.typography.labelSmall.copy(
              fontWeight = FontWeight.SemiBold,
              fontSize = 11.5.sp,
            ),
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.clip(CircleShape)
            .background(Color.White.copy(alpha = 0.25f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
      ) {
        Icon(
          painter = painterResource(R.drawable.ic_smart_display),
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.size(13.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
          text = "Video",
          color = Color.White,
          style =
            MaterialTheme.typography.labelSmall.copy(
              fontWeight = FontWeight.Bold,
              fontSize = 11.5.sp,
            ),
        )
      }
    }
  }
}

@Composable
private fun PodcastCenterPlaybackControls(
  isPlaying: Boolean,
  isLandscapeFullscreen: Boolean,
  onSeekDelta: (Long) -> Unit,
  onTogglePlayPause: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(if (isLandscapeFullscreen) 40.dp else 28.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    IconButton(
      onClick = { onSeekDelta(-10_000L) },
      modifier = Modifier.size(52.dp).background(Color.Black.copy(alpha = 0.45f), CircleShape),
    ) {
      Icon(
        painter = painterResource(R.drawable.ic_replay_10),
        contentDescription = "Seek -10s",
        tint = Color.White,
        modifier = Modifier.size(30.dp),
      )
    }

    IconButton(
      onClick = onTogglePlayPause,
      modifier = Modifier.size(68.dp).background(Color.White, CircleShape),
    ) {
      Icon(
        painter = painterResource(if (isPlaying) R.drawable.pause else R.drawable.play),
        contentDescription = if (isPlaying) "Pause" else "Play",
        tint = Color.Black,
        modifier = Modifier.size(36.dp),
      )
    }

    IconButton(
      onClick = { onSeekDelta(10_000L) },
      modifier = Modifier.size(52.dp).background(Color.Black.copy(alpha = 0.45f), CircleShape),
    ) {
      Icon(
        painter = painterResource(R.drawable.ic_forward_10),
        contentDescription = "Seek +10s",
        tint = Color.White,
        modifier = Modifier.size(30.dp),
      )
    }
  }
}

@Composable
private fun PodcastBottomSeekControls(
  isLandscapeFullscreen: Boolean,
  resizeZoom: Boolean,
  playbackSpeed: Float,
  tracks: List<VideoTrackOption>,
  selectedTrack: VideoTrackOption?,
  qualityMenuOpen: Boolean,
  displayPos: Long,
  duration: Long,
  onToggleResize: () -> Unit,
  onCycleSpeed: () -> Unit,
  onToggleQualityMenu: (Boolean) -> Unit,
  onSelectTrack: (VideoTrackOption) -> Unit,
  onToggleFullscreen: () -> Unit,
  onScrubChange: (Float) -> Unit,
  onScrubFinished: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier) {
    if (!isLandscapeFullscreen) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (tracks.isNotEmpty()) {
            VideoOptionPill(label = if (resizeZoom) "FILL" else "FIT", onClick = onToggleResize)
          }
          VideoOptionPill(label = "${playbackSpeed}x", onClick = onCycleSpeed)
          if (tracks.isNotEmpty()) {
            VideoQualitySelector(
              tracks = tracks,
              selectedTrack = selectedTrack,
              expanded = qualityMenuOpen,
              onToggleMenu = onToggleQualityMenu,
              onSelectTrack = onSelectTrack,
            )
          }
        }
        VideoFullscreenButton(isLandscapeFullscreen = false, onClick = onToggleFullscreen)
      }
    }

    val stage = SonanceStageTokens.colors
    val sliderValue = if (duration > 0) (displayPos.toFloat() / duration).coerceIn(0f, 1f) else 0f
    Slider(
      value = sliderValue,
      onValueChange = onScrubChange,
      onValueChangeFinished = onScrubFinished,
      colors =
        SliderDefaults.colors(
          thumbColor = Color.White,
          activeTrackColor = stage.accent,
          inactiveTrackColor = Color.White.copy(alpha = 0.28f),
        ),
      modifier = Modifier.fillMaxWidth().height(24.dp),
    )

    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = makeTimeString(displayPos),
        color = Color.White.copy(alpha = 0.9f),
        style = SonanceStageTokens.type.microTag.copy(fontFeatureSettings = "tnum"),
      )
      Text(
        text = makeTimeString(duration),
        color = Color.White.copy(alpha = 0.72f),
        style = SonanceStageTokens.type.microTag.copy(fontFeatureSettings = "tnum"),
      )
    }
  }
}

@Composable
private fun VideoOptionPill(label: String, onClick: () -> Unit) {
  Surface(
    onClick = onClick,
    shape = SonanceStageTokens.shapes.tag,
    color = Color.Black.copy(alpha = 0.52f),
    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
  ) {
    Text(
      text = label,
      color = Color.White,
      style =
        SonanceStageTokens.type.microTag.copy(
          fontWeight = FontWeight.SemiBold,
          fontSize = 11.sp,
        ),
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
    )
  }
}

@Composable
private fun VideoQualitySelector(
  tracks: List<VideoTrackOption>,
  selectedTrack: VideoTrackOption?,
  expanded: Boolean,
  onToggleMenu: (Boolean) -> Unit,
  onSelectTrack: (VideoTrackOption) -> Unit,
) {
  val stage = SonanceStageTokens.colors
  Box {
    VideoOptionPill(label = selectedTrack?.label ?: "Quality", onClick = { onToggleMenu(true) })

    DropdownMenu(
      expanded = expanded,
      onDismissRequest = { onToggleMenu(false) },
      modifier = Modifier.background(stage.elevated),
    ) {
      tracks.forEach { track ->
        val isSelected = track == selectedTrack
        DropdownMenuItem(
          text = {
            Text(
              text = track.label + if (track.isMuxed) "" else " (HD)",
              color = if (isSelected) stage.accent else stage.inkPrimary,
              fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
              style = SonanceStageTokens.type.body,
            )
          },
          onClick = { onSelectTrack(track) },
        )
      }
    }
  }
}

@Composable
private fun VideoFullscreenButton(isLandscapeFullscreen: Boolean, onClick: () -> Unit) {
  IconButton(
    onClick = onClick,
    modifier = Modifier.size(36.dp).background(Color.White.copy(alpha = 0.18f), CircleShape),
  ) {
    Icon(
      painter =
        painterResource(
          if (isLandscapeFullscreen) R.drawable.fullscreen_exit else R.drawable.fullscreen
        ),
      contentDescription = if (isLandscapeFullscreen) "Exit Fullscreen" else "Fullscreen",
      tint = Color.White,
      modifier = Modifier.size(18.dp),
    )
  }
}

private fun createYouTubeMediaOkHttpClient(): OkHttpClient =
  OkHttpClient.Builder()
    .proxy(YouTube.proxy)
    .addInterceptor { chain ->
      val request = chain.request()
      val host = request.url.host
      val isYouTubeMediaHost =
        host.endsWith("googlevideo.com") ||
          host.endsWith("googleusercontent.com") ||
          host.endsWith("youtube.com") ||
          host.endsWith("youtube-nocookie.com") ||
          host.endsWith("ytimg.com")
      if (!isYouTubeMediaHost) return@addInterceptor chain.proceed(request)

      val url = request.url.toString()
      val extraHeaders =
        InnerTubeXResolver.headersFor(url) ?: PlayerClient.forStreamUrl(url).mediaHeaders()

      val builder = request.newBuilder()
      for ((key, value) in extraHeaders) {
        builder.header(key, value)
      }
      YouTube.cookie?.let { cookie -> builder.header("Cookie", cookie) }
      chain.proceed(builder.build())
    }
    .build()

private fun buildPodcastMediaSource(
  context: Context,
  option: VideoTrackOption,
  okHttpClient: OkHttpClient,
): MediaSource {
  val okHttpFactory = OkHttpDataSource.Factory(okHttpClient)
  val chunkedFactory = ChunkedDataSource.Factory(okHttpFactory, 1024 * 1024L)
  val upstreamFactory = DefaultDataSource.Factory(context, chunkedFactory)
  val mediaSourceFactory = DefaultMediaSourceFactory(upstreamFactory)

  val videoMediaItem =
    MediaItem.Builder()
      .setUri(option.videoUrl)
      .setMimeType(inferVideoMimeType(option.videoUrl))
      .build()
  val videoSource = mediaSourceFactory.createMediaSource(videoMediaItem)

  val audioUrl = option.audioUrl?.takeIf { it.isNotBlank() } ?: return videoSource
  val audioMime = inferAudioMimeType(audioUrl)
  val audioItem =
    MediaItem.Builder()
      .setUri(audioUrl)
      .apply { if (audioMime != null) setMimeType(audioMime) }
      .build()
  return MergingMediaSource(videoSource, mediaSourceFactory.createMediaSource(audioItem))
}

private fun inferVideoMimeType(url: String): String =
  when {
    url.contains("mp4", ignoreCase = true) || url.contains("googlevideo", ignoreCase = true) ->
      MimeTypes.VIDEO_MP4
    url.contains("webm", ignoreCase = true) -> MimeTypes.VIDEO_WEBM
    else -> MimeTypes.APPLICATION_M3U8
  }

private fun inferAudioMimeType(url: String): String? =
  when {
    url.contains("mp4", ignoreCase = true) || url.contains("m4a", ignoreCase = true) ->
      MimeTypes.AUDIO_AAC
    url.contains("webm", ignoreCase = true) || url.contains("opus", ignoreCase = true) ->
      MimeTypes.AUDIO_OPUS
    else -> null
  }
