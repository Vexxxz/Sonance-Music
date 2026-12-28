package vex.sonance.app.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.PlayerButtonsStyle
import vex.sonance.app.db.entities.LyricsEntity
import vex.sonance.app.di.LyricsHelperEntryPoint
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.ui.component.Lyrics
import vex.sonance.app.ui.theme.SonanceStageTokens

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun InlineLyricsView(
  mediaMetadata: MediaMetadata?,
  showLyrics: Boolean,
  modifier: Modifier = Modifier,
  sliderPositionProvider: () -> Long? = { null },
  livePositionProvider: (() -> Long)? = null,
) {
  val colors = SonanceStageTokens.colors
  val playerConnection = LocalPlayerConnection.current ?: return
  val castHandler =
    remember(playerConnection) {
      runCatching { playerConnection.service.castConnectionHandler }.getOrNull()
    }
  val isCasting by castHandler?.isCasting?.collectAsState() ?: remember { mutableStateOf(false) }
  val castPosition by
    castHandler?.castPosition?.collectAsState() ?: remember { mutableLongStateOf(0L) }
  val resolvedLivePositionProvider =
    livePositionProvider ?: if (isCasting) ({ castPosition }) else null
  val currentLyrics by playerConnection.currentLyrics.collectAsState(initial = null)
  val lyrics = remember(currentLyrics) { currentLyrics?.lyrics?.trim() }
  val context = LocalContext.current
  val database = LocalDatabase.current
  val coroutineScope = rememberCoroutineScope()

  LaunchedEffect(mediaMetadata?.id, currentLyrics) {
    if (mediaMetadata != null && currentLyrics == null) {
      delay(500)
      coroutineScope.launch(Dispatchers.IO) {
        try {
          val existing = database.lyrics(mediaMetadata.id).firstOrNull()
          if (existing != null) return@launch
          val entryPoint =
            EntryPointAccessors.fromApplication(
              context.applicationContext,
              LyricsHelperEntryPoint::class.java,
            )
          val fetched = entryPoint.lyricsHelper().getLyrics(mediaMetadata)
          database.query {
            upsert(
              LyricsEntity(
                mediaMetadata.id,
                fetched.lyrics ?: "",
                fetched.providerName,
              )
            )
          }
        } catch (_: Exception) {}
      }
    }
  }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.Center,
  ) {
    when {
      lyrics == null -> ContainedLoadingIndicator()
      lyrics == LyricsEntity.LYRICS_NOT_FOUND -> {
        Text(
          text = stringResource(R.string.lyrics_not_found),
          style = SonanceStageTokens.type.body,
          color = colors.inkSecondary,
          textAlign = TextAlign.Center,
        )
      }
      else -> {
        ProvideTextStyle(
          value =
            MaterialTheme.typography.bodyMedium.copy(
              fontSize = 14.sp,
              textAlign = TextAlign.Center,
            )
        ) {
          Lyrics(
            sliderPositionProvider = sliderPositionProvider,
            livePositionProvider = resolvedLivePositionProvider,
            modifier = Modifier.padding(horizontal = 4.dp),
            showLyrics = showLyrics,
          )
        }
      }
    }
  }
}

@Composable
internal fun StageTopUtilityBar(
  channelLabel: String,
  isLive: Boolean,
  isError: Boolean,
  hasTrack: Boolean,
  reducedMotion: Boolean,
  onCollapse: () -> Unit,
  onOpenVideo: () -> Unit,
  onOpenMenu: () -> Unit,
  onLabelClick: (() -> Unit)? = null,
  showDivider: Boolean = true,
) {
  val colors = SonanceStageTokens.colors
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.weight(1f),
      ) {
        StageTransportKey(
          iconRes = R.drawable.expand_more,
          contentDescription = "Tutup pemutar",
          width = 34.dp,
          height = 34.dp,
          enabled = true,
          isActive = false,
          isPrimaryActuator = false,
          reducedMotion = reducedMotion,
          shape = CircleShape,
          onClick = onCollapse,
        )

        if (channelLabel.isNotBlank()) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier =
              Modifier.clip(CircleShape)
                .then(
                  if (onLabelClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onLabelClick)
                  } else {
                    Modifier
                  }
                )
                .padding(horizontal = 6.dp, vertical = 4.dp),
          ) {
            Text(
              text = channelLabel,
              style = SonanceStageTokens.type.caption,
              color = if (isError) colors.error else colors.inkSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            if (onLabelClick != null) {
              Icon(
                painter = painterResource(R.drawable.ic_nav_chevron_right),
                contentDescription = null,
                tint = colors.inkMuted,
                modifier = Modifier.size(14.dp),
              )
            }
          }
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        StageAudioVideoSwitch(
          enabled = hasTrack,
          reducedMotion = reducedMotion,
          onSelectVideo = onOpenVideo,
        )

        StageTransportKey(
          iconRes = R.drawable.more_horiz,
          contentDescription = "Menu pemutar",
          width = 34.dp,
          height = 34.dp,
          enabled = hasTrack,
          disabledReason = if (!hasTrack) "Tidak ada lagu yang dimuat" else null,
          isActive = false,
          isPrimaryActuator = false,
          reducedMotion = reducedMotion,
          shape = CircleShape,
          onClick = onOpenMenu,
        )
      }
    }

    if (showDivider) {
      HorizontalDivider(thickness = 1.dp, color = colors.border.copy(alpha = 0.6f))
    }
  }
}

@Composable
private fun StageAudioVideoSwitch(
  enabled: Boolean,
  reducedMotion: Boolean,
  onSelectVideo: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val buttonAccent = resolveStageButtonAccent()
  val isClean = LocalPlayerButtonsStyle.current == PlayerButtonsStyle.MINIMAL
  val videoInteraction = remember { MutableInteractionSource() }
  val isVideoHovered by videoInteraction.collectIsHoveredAsState()
  val isVideoPressed by videoInteraction.collectIsPressedAsState()
  val isVideoFocused by videoInteraction.collectIsFocusedAsState()

  val scale by
    animateFloatAsState(
      targetValue =
        when {
          !enabled -> 1f
          isVideoPressed -> 0.94f
          isVideoHovered -> 1.03f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "avSwitchScale",
    )

  val videoBg by
    animateColorAsState(
      targetValue =
        when {
          isVideoPressed && enabled -> buttonAccent.copy(alpha = 0.22f)
          isVideoHovered && enabled -> if (isClean) colors.inkPrimary.copy(alpha = 0.10f) else colors.elevated
          isClean -> Color.Transparent
          else -> colors.sleeve
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "avSwitchBg",
    )

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.height(30.dp)
        .alpha(if (enabled) 1f else 0.52f)
        .clip(CircleShape)
        .background(if (isClean) Color.Transparent else colors.tray, CircleShape)
        .border(1.dp, if (isClean) Color.Transparent else colors.border, CircleShape)
        .padding(2.5.dp),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.fillMaxHeight()
          .clip(CircleShape)
          .background(buttonAccent, CircleShape)
          .padding(horizontal = 9.dp),
    ) {
      Text(
        text = "AUDIO",
        style = SonanceStageTokens.type.microTag.copy(fontSize = 8.5.sp, lineHeight = 10.sp),
        color = contrastIconTintForButton(buttonAccent, colors.tray),
      )
    }

    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.fillMaxHeight()
          .graphicsLayer {
            scaleX = scale
            scaleY = scale
          }
          .then(
            if (isVideoFocused) {
              Modifier.border(2.dp, colors.accent, CircleShape)
            } else {
              Modifier
            }
          )
          .clip(CircleShape)
          .background(videoBg, CircleShape)
          .hoverable(videoInteraction, enabled = enabled)
          .focusable(interactionSource = videoInteraction)
          .onPreviewKeyEvent { keyEvent ->
            if (
              enabled &&
                keyEvent.type == KeyEventType.KeyUp &&
                (keyEvent.key == Key.Enter || keyEvent.key == Key.Spacebar)
            ) {
              onSelectVideo()
              true
            } else {
              false
            }
          }
          .clickable(
            enabled = enabled,
            interactionSource = videoInteraction,
            indication = null,
            role = Role.Button,
            onClick = onSelectVideo,
          )
          .padding(horizontal = 9.dp),
    ) {
      Text(
        text = "VIDEO",
        style = SonanceStageTokens.type.microTag.copy(fontSize = 8.5.sp, lineHeight = 10.sp),
        color = if (isVideoHovered && enabled) colors.inkPrimary else colors.inkSecondary,
      )
    }
  }
}
