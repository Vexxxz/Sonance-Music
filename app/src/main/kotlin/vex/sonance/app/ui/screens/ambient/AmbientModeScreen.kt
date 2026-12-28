package vex.sonance.app.ui.screens.ambient

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import kotlin.math.abs
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.constants.AmbientArtScaleKey
import vex.sonance.app.constants.AmbientFullScreenArtKey
import vex.sonance.app.constants.AmbientShowArtKey
import vex.sonance.app.constants.AmbientShowArtistKey
import vex.sonance.app.constants.AmbientShowLyricsKey
import vex.sonance.app.constants.AmbientShowTitleKey
import vex.sonance.app.constants.AmbientSpacingKey
import vex.sonance.app.extensions.togglePlayPause
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.ui.player.InlineLyricsView
import vex.sonance.app.ui.screens.settings.AmbientSettingsContent
import vex.sonance.app.utils.rememberPreference

/** Full-screen landscape Ambient Mode with artwork/canvas, live lyrics, and gesture controls. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AmbientModeScreen(navController: NavController) {
  val context = LocalContext.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

  val artScale by rememberPreference(AmbientArtScaleKey, 0.85f)
  val showArt by rememberPreference(AmbientShowArtKey, true)
  rememberPreference(AmbientFullScreenArtKey, false)
  val showTitle by rememberPreference(AmbientShowTitleKey, false)
  val showArtist by rememberPreference(AmbientShowArtistKey, false)
  val showLyrics by rememberPreference(AmbientShowLyricsKey, true)
  val spacing by rememberPreference(AmbientSpacingKey, 32f)

  AmbientSystemUiEffect(context = context)
  BackHandler { navController.popBackStack() }

  var showSettingsSheet by remember { mutableStateOf(false) }
  var swipeThresholdX by remember { mutableFloatStateOf(0f) }
  var swipeThresholdY by remember { mutableFloatStateOf(0f) }
  val audioManager =
    remember(context) {
      context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

  Box(
    modifier =
      Modifier.fillMaxSize().pointerInput(Unit) {
        detectDragGestures(
          onDragEnd = {
            if (abs(swipeThresholdX) > 150f && abs(swipeThresholdX) > abs(swipeThresholdY)) {
              if (swipeThresholdX > 0) playerConnection.player.seekToPreviousMediaItem()
              else playerConnection.seekToNext()
            }
            swipeThresholdX = 0f
            swipeThresholdY = 0f
          },
          onDrag = { change, dragAmount ->
            change.consume()
            swipeThresholdX += dragAmount.x
            swipeThresholdY += dragAmount.y

            if (abs(dragAmount.y) > 10f && abs(dragAmount.y) > abs(dragAmount.x)) {
              adjustMusicVolume(audioManager, dragAmount.y)
              swipeThresholdY = 0f
            }
          },
        )
      }
  ) {
    AmbientGlowBackground(mediaMetadata = mediaMetadata, modifier = Modifier.fillMaxSize())

    Row(
      modifier = Modifier.fillMaxSize().safeDrawingPadding(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (showArt) {
        AmbientArtworkPanel(
          mediaMetadata = mediaMetadata,
          artScale = artScale,
          showLyrics = showLyrics,
          showTitle = showTitle,
          showArtist = showArtist,
          spacing = spacing,
          onDoubleTap = { playerConnection.togglePlayPause() },
          modifier = Modifier.weight(1f).fillMaxHeight(),
        )
      }

      if (showLyrics) {
        AmbientLyricsPanel(
          mediaMetadata = mediaMetadata,
          showArt = showArt,
          spacing = spacing,
          playerConnection = playerConnection,
          modifier = Modifier.weight(1f).fillMaxHeight(),
        )
      }
    }

    AmbientTopMenu(
      onOpenSettings = { showSettingsSheet = true },
      onNavigateBack = { navController.popBackStack() },
      modifier = Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(16.dp),
    )

    if (showSettingsSheet) {
      AmbientSettingsDialog(onDismiss = { showSettingsSheet = false })
    }
  }
}

@Composable
private fun AmbientSystemUiEffect(context: Context) {
  DisposableEffect(Unit) {
    val activity = context as? Activity
    val originalOrientation =
      activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

    val window = activity?.window
    val controller = window?.let { WindowInsetsControllerCompat(it, it.decorView) }
    if (window != null && controller != null) {
      window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
      controller.systemBarsBehavior =
        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    onDispose {
      activity?.requestedOrientation = originalOrientation
      if (window != null) {
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        controller?.show(WindowInsetsCompat.Type.systemBars())
      }
    }
  }
}

@Composable
private fun AmbientArtworkPanel(
  mediaMetadata: MediaMetadata?,
  artScale: Float,
  showLyrics: Boolean,
  showTitle: Boolean,
  showArtist: Boolean,
  spacing: Float,
  onDoubleTap: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier.padding(
        start = if (showLyrics) spacing.dp else 0.dp,
        end = if (showLyrics) (spacing / 2).dp else 0.dp,
        top = 32.dp,
        bottom = 32.dp,
      ),
    contentAlignment = if (showLyrics) Alignment.CenterEnd else Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Box(
        modifier =
          Modifier.fillMaxHeight(artScale)
            .aspectRatio(1f)
            .clip(RoundedCornerShape(16.dp))
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { onDoubleTap() }) }
      ) {
        AsyncImage(
          model = mediaMetadata?.thumbnailUrl,
          contentDescription = "Album Art",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
        AmbientCanvasBackground(modifier = Modifier.fillMaxSize())
      }

      if (showTitle || showArtist) {
        Spacer(modifier = Modifier.height(16.dp))
        if (showTitle) {
          Text(
            text = mediaMetadata?.title.orEmpty(),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        if (showArtist) {
          Text(
            text = mediaMetadata?.artists?.joinToString { it.name }.orEmpty(),
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White.copy(alpha = 0.7f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
private fun AmbientLyricsPanel(
  mediaMetadata: MediaMetadata?,
  showArt: Boolean,
  spacing: Float,
  playerConnection: PlayerConnection,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier.padding(
        start = if (showArt) (spacing / 2).dp else 32.dp,
        end = if (showArt) spacing.dp else 32.dp,
        top = 32.dp,
        bottom = 32.dp,
      ),
    contentAlignment = if (showArt) Alignment.CenterStart else Alignment.Center,
  ) {
    InlineLyricsView(
      mediaMetadata = mediaMetadata,
      showLyrics = true,
      modifier = if (showArt) Modifier else Modifier.fillMaxWidth(0.6f),
    )
  }
}

@Composable
private fun AmbientTopMenu(
  onOpenSettings: () -> Unit,
  onNavigateBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = vex.sonance.app.ui.theme.SonanceStageTokens.colors
  var expandedMenu by remember { mutableStateOf(false) }

  Box(modifier = modifier) {
    vex.sonance.app.ui.component.StageKeyButton(
      onClick = { expandedMenu = true },
      size = 38.dp,
    ) {
      Icon(
        imageVector = Icons.Rounded.MoreVert,
        contentDescription = "Menu",
        modifier = Modifier.size(18.dp),
      )
    }

    DropdownMenu(
      expanded = expandedMenu,
      onDismissRequest = { expandedMenu = false },
      containerColor = colors.elevated,
    ) {
      DropdownMenuItem(
        text = { Text("Settings", style = vex.sonance.app.ui.theme.SonanceStageTokens.type.body) },
        leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
        colors =
          androidx.compose.material3.MenuDefaults.itemColors(
            textColor = colors.inkPrimary,
            leadingIconColor = colors.accent,
          ),
        onClick = {
          expandedMenu = false
          onOpenSettings()
        },
      )
      DropdownMenuItem(
        text = { Text("Back", style = vex.sonance.app.ui.theme.SonanceStageTokens.type.body) },
        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null) },
        colors =
          androidx.compose.material3.MenuDefaults.itemColors(
            textColor = colors.inkPrimary,
            leadingIconColor = colors.accent,
          ),
        onClick = {
          expandedMenu = false
          onNavigateBack()
        },
      )
    }
  }
}

@Composable
private fun AmbientSettingsDialog(onDismiss: () -> Unit) {
  val colors = vex.sonance.app.ui.theme.SonanceStageTokens.colors
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onDismiss,
          )
          .padding(16.dp),
      contentAlignment = Alignment.CenterEnd,
    ) {
      Surface(
        modifier =
          Modifier.fillMaxHeight()
            .fillMaxWidth(0.5f)
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
            ) {}, // Consume taps inside the panel so they don't dismiss the dialog.
        shape = vex.sonance.app.ui.theme.SonanceStageTokens.shapes.sheet,
        color = colors.elevated,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.borderStrong),
      ) {
        AmbientSettingsContent(modifier = Modifier.padding(10.dp))
      }
    }
  }
}

private fun adjustMusicVolume(audioManager: AudioManager, dragDeltaY: Float) {
  val currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
  val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
  val direction =
    when {
      dragDeltaY < 0 && currentVolume < maxVolume -> AudioManager.ADJUST_RAISE
      dragDeltaY > 0 && currentVolume > 0 -> AudioManager.ADJUST_LOWER
      else -> return
    }
  audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
}
