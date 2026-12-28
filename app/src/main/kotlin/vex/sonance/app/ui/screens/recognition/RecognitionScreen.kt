package vex.sonance.app.ui.screens.recognition

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import java.time.LocalDateTime
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.RecognitionHistory
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.queues.YouTubeQueue
import vex.sonance.app.recognition.MusicRecognitionService
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.StageStatusStrip
import vex.sonance.app.ui.component.StageTopHeader
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.ui.theme.rememberStageReducedMotion
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.SongItem
import vex.sonance.shazamkit.models.RecognitionResult
import vex.sonance.shazamkit.models.RecognitionStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecognitionScreen(navController: NavController) {
  val colors = SonanceStageTokens.colors
  val context = LocalContext.current
  val database = LocalDatabase.current
  val coroutineScope = rememberCoroutineScope()

  LaunchedEffect(Unit) { MusicRecognitionService.reset() }
  DisposableEffect(Unit) { onDispose { MusicRecognitionService.reset() } }

  val recognitionStatus by MusicRecognitionService.recognitionStatus.collectAsState()

  var hasPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  var permissionDeniedNotice by remember { mutableStateOf(false) }

  val permissionLauncher =
    rememberLauncherForActivityResult(contract = ActivityResultContracts.RequestPermission()) {
      isGranted ->
      hasPermission = isGranted
      permissionDeniedNotice = !isGranted
      if (isGranted) {
        coroutineScope.launch { MusicRecognitionService.recognize(context) }
      }
    }

  fun startRecognition() {
    permissionDeniedNotice = false
    if (hasPermission) {
      coroutineScope.launch { MusicRecognitionService.recognize(context) }
    } else {
      permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }
  }

  Box(modifier = Modifier.fillMaxSize().background(colors.canvas)) {
    ThematicFullPageBackground(modifier = Modifier.fillMaxSize())

    AnimatedContent(
      targetState = recognitionStatus,
      transitionSpec = { fadeIn(tween(180)).togetherWith(fadeOut(tween(140))) },
      label = "main_content",
    ) { status ->
      if (status is RecognitionStatus.Success) {
        val playerConnection = LocalPlayerConnection.current
        var playError by remember { mutableStateOf<String?>(null) }
        var playLoading by remember { mutableStateOf(false) }

        SuccessState(
          result = status.result,
          isPlayLoading = playLoading,
          playError = playError,
          onPlayOnApp = { result ->
            playLoading = true
            playError = null
            coroutineScope.launch(Dispatchers.IO) {
              val searchQuery = "${result.title} ${result.artist}"
              YouTube.search(searchQuery, YouTube.SearchFilter.FILTER_SONG)
                .onSuccess { searchResult ->
                  val song = searchResult.items.firstOrNull() as? SongItem
                  withContext(Dispatchers.Main) {
                    playLoading = false
                    if (song != null) {
                      playerConnection?.playQueue(YouTubeQueue.radio(song.toMediaMetadata()))
                    } else {
                      playError = "Trek tidak ditemukan di katalog streaming"
                    }
                  }
                }
                .onFailure {
                  withContext(Dispatchers.Main) {
                    playLoading = false
                    playError = "Gagal mencari lagu. Periksa koneksi internet"
                  }
                }
            }
          },
          onTryAgain = ::startRecognition,
          onClose = MusicRecognitionService::reset,
          onSaveToHistory = { result ->
            coroutineScope.launch(Dispatchers.IO) { saveRecognitionResult(database, result) }
          },
        )
      } else {
        val topPad =
          WindowInsets.systemBars.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding()
        Scaffold(
          containerColor = Color.Transparent,
          topBar = {
            StageTopHeader(
              kicker = "TEBAK LAGU",
              title = stringResource(R.string.recognize_music),
              onBack = { navController.navigateUp() },
              actions = {
                StageKeyButton(
                  contentDescription = stringResource(R.string.recognition_history),
                  onClick = { navController.navigate("recognition_history") },
                  size = 42.dp,
                  shape = CircleShape,
                ) {
                  Icon(
                    painter = painterResource(R.drawable.history),
                    contentDescription = null,
                    modifier = Modifier.size(19.dp),
                  )
                }
              },
              modifier = Modifier.padding(top = topPad + 8.dp),
            )
          },
        ) { paddingValues ->
          Column(
            modifier =
              Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
          ) {
            if (permissionDeniedNotice) {
              StageStatusStrip(
                message = "Izin mikrofon diperlukan untuk mendengar musik di sekitarmu.",
                isError = true,
                actionLabel = "Izinkan",
                onAction = ::startRecognition,
                modifier = Modifier.padding(bottom = 24.dp),
              )
            }

            when (status) {
              is RecognitionStatus.Ready -> ReadyState(onStartRecognition = ::startRecognition)
              is RecognitionStatus.Listening ->
                ListeningState(onCancel = MusicRecognitionService::reset)
              is RecognitionStatus.Processing -> ProcessingState()
              is RecognitionStatus.NoMatch ->
                RecognitionRetryState(
                  iconRes = R.drawable.close,
                  title = stringResource(R.string.no_match_found),
                  message = status.message,
                  onTryAgain = ::startRecognition,
                )
              is RecognitionStatus.Error ->
                RecognitionRetryState(
                  iconRes = R.drawable.error,
                  title = stringResource(R.string.recognition_error),
                  message = status.message,
                  onTryAgain = ::startRecognition,
                )
              else -> Unit
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ReadyState(onStartRecognition: () -> Unit) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val idlePulse =
    if (reducedMotion) 1f
    else {
      val transition = rememberInfiniteTransition(label = "readyPulse")
      transition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec =
          infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
          ),
        label = "scale",
      ).value
    }

  val dialScale =
    when {
      isPressed -> 0.92f
      isHovered -> 1.05f
      else -> idlePulse
    }

  BoxWithConstraints(
    modifier = Modifier.fillMaxWidth(),
    contentAlignment = Alignment.Center,
  ) {
    val dialSize = if (maxWidth < 340.dp) 124.dp else 156.dp

    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Box(
          modifier =
            Modifier
              .size(dialSize + 36.dp)
              .clip(CircleShape)
              .border(1.dp, colors.accent.copy(alpha = 0.24f), CircleShape)
        )
        Box(
          modifier =
            Modifier
              .size(dialSize + 18.dp)
              .clip(CircleShape)
              .border(1.dp, colors.accent.copy(alpha = 0.42f), CircleShape)
        )

        Box(
          modifier =
            Modifier
              .size(dialSize)
              .graphicsLayer {
                scaleX = dialScale
                scaleY = dialScale
              }
              .then(
                if (isFocused) Modifier.border(3.dp, colors.accent, CircleShape).padding(3.dp)
                else Modifier
              )
              .clip(CircleShape)
              .background(colors.accent)
              .hoverable(interactionSource = interactionSource)
              .focusable(interactionSource = interactionSource)
              .onPreviewKeyEvent { keyEvent ->
                if (
                  keyEvent.type == KeyEventType.KeyUp &&
                    (keyEvent.key == Key.Enter || keyEvent.key == Key.Spacebar)
                ) {
                  onStartRecognition()
                  true
                } else {
                  false
                }
              }
              .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onStartRecognition,
              ),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            painter = painterResource(R.drawable.music_note),
            contentDescription = stringResource(R.string.tap_to_recognize),
            modifier = Modifier.size(if (this@BoxWithConstraints.maxWidth < 340.dp) 46.dp else 56.dp),
            tint = colors.onAccent,
          )
        }
      }

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = stringResource(R.string.tap_to_recognize),
          style = SonanceStageTokens.type.stageHeadline,
          color = colors.inkPrimary,
          textAlign = TextAlign.Center,
        )
        Text(
          text = "Arahkan ponsel ke sumber audio untuk mengenali lagu seketika",
          style = SonanceStageTokens.type.caption,
          color = colors.inkSecondary,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}

@Composable
private fun ListeningState(onCancel: () -> Unit) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(28.dp),
  ) {
    Surface(
      shape = SonanceStageTokens.shapes.stageHero,
      color = colors.sleeve,
      border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.42f)),
      modifier = Modifier.fillMaxWidth().widthIn(max = 320.dp),
    ) {
      Box(
        modifier = Modifier.height(148.dp).fillMaxWidth().padding(20.dp),
        contentAlignment = Alignment.Center,
      ) {
        val animatables = remember { List(5) { Animatable(0.32f + it * 0.1f) } }

        LaunchedEffect(reducedMotion) {
          if (!reducedMotion) {
            animatables.forEach { animatable ->
              launch {
                while (true) {
                  animatable.animateTo(
                    targetValue = Random.nextFloat() * 0.72f + 0.24f,
                    animationSpec =
                      tween(durationMillis = Random.nextInt(260, 520), easing = LinearEasing),
                  )
                }
              }
            }
          }
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(14.dp),
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.height(104.dp),
        ) {
          animatables.forEachIndexed { idx, animatable ->
            Box(
              modifier =
                Modifier
                  .width(18.dp)
                  .fillMaxHeight(if (reducedMotion) 0.4f + (idx % 3) * 0.2f else animatable.value)
                  .clip(CircleShape)
                  .background(if (idx == 2) colors.accent else colors.accent.copy(alpha = 0.72f))
            )
          }
        }
      }
    }

    Text(
      text = stringResource(R.string.listening),
      style = SonanceStageTokens.type.stageHeadline,
      color = colors.inkPrimary,
      modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )

    StageActionButton(
      label = stringResource(R.string.cancel),
      onClick = onCancel,
      tone = StageButtonTone.Secondary,
      leadingIconRes = R.drawable.close,
    )
  }
}

@Composable
private fun ProcessingState() {
  val colors = SonanceStageTokens.colors
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(24.dp),
  ) {
    Box(modifier = Modifier.size(128.dp), contentAlignment = Alignment.Center) {
      CircularProgressIndicator(
        modifier = Modifier.fillMaxSize(),
        color = colors.accent,
        strokeWidth = 5.dp,
      )
      Surface(
        modifier = Modifier.size(92.dp),
        shape = CircleShape,
        color = colors.sleeve,
        border = BorderStroke(1.dp, colors.borderStrong),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            painter = painterResource(R.drawable.music_note),
            contentDescription = null,
            modifier = Modifier.size(38.dp),
            tint = colors.accent,
          )
        }
      }
    }

    Text(
      text = stringResource(R.string.processing),
      style = SonanceStageTokens.type.stageHeadline,
      color = colors.inkPrimary,
      modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
  }
}

@Composable
private fun SuccessState(
  result: RecognitionResult,
  isPlayLoading: Boolean,
  playError: String?,
  onPlayOnApp: (RecognitionResult) -> Unit,
  onTryAgain: () -> Unit,
  onClose: () -> Unit,
  onSaveToHistory: (RecognitionResult) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()

  LaunchedEffect(result) { onSaveToHistory(result) }

  val highResImageUrl =
    (result.coverArtHqUrl ?: result.coverArtUrl)?.replace("400x400", "1000x1000")

  Box(modifier = Modifier.fillMaxSize().background(colors.canvas)) {
    ThematicFullPageBackground(modifier = Modifier.fillMaxSize())

    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(
            Brush.verticalGradient(
              colors =
                listOf(
                  colors.accent.copy(alpha = 0.14f),
                  colors.canvas.copy(alpha = 0.65f),
                  colors.canvas,
                )
            )
          )
    )

    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
          .windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom))
          .padding(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        StageKeyButton(
          contentDescription = stringResource(R.string.close),
          onClick = onClose,
          size = 42.dp,
          shape = CircleShape,
        ) {
          Icon(
            painter = painterResource(R.drawable.close),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
        }

        StageActionButton(
          label = stringResource(R.string.re_listen),
          onClick = onTryAgain,
          tone = StageButtonTone.Secondary,
          leadingIconRes = R.drawable.mic,
          minHeight = 40.dp,
          shape = SonanceStageTokens.shapes.control,
        )
      }

      Box(
        modifier = Modifier.fillMaxWidth().weight(1f),
        contentAlignment = Alignment.Center,
      ) {
        BoxWithConstraints(
          modifier = Modifier.fillMaxWidth(),
          contentAlignment = Alignment.Center,
        ) {
          val sleeveWidth = minOf(maxWidth * 0.78f, 300.dp)
          Box(contentAlignment = Alignment.Center) {
            Box(
              modifier =
                Modifier
                  .size(sleeveWidth)
                  .offset(x = 8.dp, y = 8.dp)
                  .graphicsLayer {
                    if (!reducedMotion) {
                      rotationZ = 2.1f
                    }
                  }
                  .clip(SonanceStageTokens.shapes.stageHero)
                  .background(colors.accent.copy(alpha = 0.16f))
                  .border(
                    1.dp,
                    colors.accent.copy(alpha = 0.45f),
                    SonanceStageTokens.shapes.stageHero,
                  )
            )

            AsyncImage(
              model = highResImageUrl,
              contentDescription = result.title,
              modifier =
                Modifier
                  .size(sleeveWidth)
                  .aspectRatio(1f)
                  .clip(SonanceStageTokens.shapes.stageHero)
                  .border(1.5.dp, colors.borderStrong, SonanceStageTokens.shapes.stageHero),
              contentScale = ContentScale.Crop,
            )
          }
        }
      }

      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (!playError.isNullOrBlank()) {
          StageStatusStrip(message = playError, isError = true)
        }

        Surface(
          shape = SonanceStageTokens.shapes.sleeve,
          color = colors.sleeve,
          border = BorderStroke(1.dp, colors.borderStrong),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Text(
                text = "COCOK DITEMUKAN",
                style = SonanceStageTokens.type.microTag,
                color = colors.accent,
              )
              Text(
                text = result.title,
                style = SonanceStageTokens.type.stageHeadline,
                color = colors.inkPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = result.artist,
                style = SonanceStageTokens.type.body,
                color = colors.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            StageKeyButton(
              contentDescription = stringResource(R.string.play_on_app),
              onClick = { onPlayOnApp(result) },
              enabled = !isPlayLoading,
              disabledReason = if (isPlayLoading) "Mencari..." else null,
              size = 60.dp,
              shape = CircleShape,
              containerColor = colors.accent,
              contentColor = colors.onAccent,
            ) {
              if (isPlayLoading) {
                CircularProgressIndicator(
                  modifier = Modifier.size(22.dp),
                  strokeWidth = 2.dp,
                  color = colors.onAccent,
                )
              } else {
                Icon(
                  painter = painterResource(R.drawable.play),
                  contentDescription = null,
                  modifier = Modifier.size(28.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun RecognitionRetryState(
  iconRes: Int,
  title: String,
  message: String,
  onTryAgain: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(18.dp),
    modifier = Modifier.fillMaxWidth().widthIn(max = 360.dp),
  ) {
    Surface(
      modifier = Modifier.size(104.dp),
      shape = CircleShape,
      color = colors.error.copy(alpha = 0.12f),
      border = BorderStroke(1.5.dp, colors.error.copy(alpha = 0.45f)),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          painter = painterResource(iconRes),
          contentDescription = null,
          modifier = Modifier.size(42.dp),
          tint = colors.error,
        )
      }
    }

    Text(
      text = title,
      style = SonanceStageTokens.type.stageHeadline,
      color = colors.inkPrimary,
      textAlign = TextAlign.Center,
    )

    Text(
      text = message,
      style = SonanceStageTokens.type.body,
      color = colors.inkSecondary,
      textAlign = TextAlign.Center,
      modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )

    StageActionButton(
      label = stringResource(R.string.try_again),
      onClick = onTryAgain,
      tone = StageButtonTone.Primary,
      leadingIconRes = R.drawable.refresh,
      minHeight = 48.dp,
    )
  }
}

private fun saveRecognitionResult(database: MusicDatabase, result: RecognitionResult) {
  database.query {
    insert(
      RecognitionHistory(
        trackId = result.trackId,
        title = result.title,
        artist = result.artist,
        album = result.album,
        coverArtUrl = result.coverArtUrl,
        coverArtHqUrl = result.coverArtHqUrl,
        genre = result.genre,
        releaseDate = result.releaseDate,
        label = result.label,
        shazamUrl = result.shazamUrl,
        appleMusicUrl = result.appleMusicUrl,
        spotifyUrl = result.spotifyUrl,
        isrc = result.isrc,
        youtubeVideoId = result.youtubeVideoId,
        recognizedAt = LocalDateTime.now(),
      )
    )
  }
}
