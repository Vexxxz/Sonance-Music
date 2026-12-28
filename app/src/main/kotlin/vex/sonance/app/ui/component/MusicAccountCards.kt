package vex.sonance.app.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import coil3.compose.AsyncImage
import vex.sonance.app.R
import vex.sonance.app.constants.AccountNameKey
import vex.sonance.app.constants.InnerTubeCookieKey
import vex.sonance.app.constants.SpotifyAccountAvatarUrlKey
import vex.sonance.app.constants.SpotifyAccountNameKey
import vex.sonance.app.constants.SpotifySpDcKey
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.rememberStageReducedMotion
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.viewmodels.HomeViewModel
import vex.sonance.innertube.utils.hasSupportedYouTubeAuthCookie

@Composable
fun MusicAccountCardsRow(
  onNavigate: (String) -> Unit,
  modifier: Modifier = Modifier,
  homeViewModel: HomeViewModel = hiltViewModel(),
  highlightYtm: Boolean = false,
  highlightSpotify: Boolean = false,
) {
  val colors = SonanceStageTokens.colors
  val (innerTubeCookie) = rememberPreference(InnerTubeCookieKey, "")
  val (accountNamePref) = rememberPreference(AccountNameKey, "")
  val accountName by homeViewModel.accountName.collectAsState()
  val accountImageUrl by homeViewModel.accountImageUrl.collectAsState()
  val isYtmLoggedIn = remember(innerTubeCookie) { hasSupportedYouTubeAuthCookie(innerTubeCookie) }
  val ytmDisplayName = accountNamePref.ifBlank { if (accountName != "Guest") accountName else "" }

  val (spotifySpDc) = rememberPreference(SpotifySpDcKey, "")
  val (spotifyAccountName) = rememberPreference(SpotifyAccountNameKey, "")
  val (spotifyAvatarUrl) = rememberPreference(SpotifyAccountAvatarUrlKey, "")
  val isSpotifyConnected = spotifySpDc.isNotBlank()

  BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
    val stack = maxWidth < 330.dp
    if (stack) {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        AccountSleeveModule(
          title = "YouTube Music",
          statusText =
            when {
              isYtmLoggedIn && ytmDisplayName.isNotBlank() -> ytmDisplayName
              isYtmLoggedIn -> "Terhubung"
              else -> "Belum terhubung"
            },
          isConnected = isYtmLoggedIn,
          actionLabel = if (isYtmLoggedIn) "KELOLA" else "HUBUNGKAN",
          avatarUrl = if (isYtmLoggedIn) accountImageUrl else null,
          fallbackInitial = ytmDisplayName.firstOrNull()?.uppercaseChar()?.toString(),
          badgeIconRes = R.drawable.ic_youtube_music,
          badgeTint = Color.Unspecified,
          isHighlighted = highlightYtm,
          shape = SonanceStageTokens.shapes.sleeve,
          onClick = { onNavigate(if (isYtmLoggedIn) "settings/youtube_music" else "login") },
          modifier = Modifier.fillMaxWidth(),
        )
        AccountSleeveModule(
          title = "Spotify",
          statusText =
            when {
              isSpotifyConnected && spotifyAccountName.isNotBlank() -> spotifyAccountName
              isSpotifyConnected -> "Terhubung"
              else -> "Belum terhubung"
            },
          isConnected = isSpotifyConnected,
          actionLabel = if (isSpotifyConnected) "KELOLA" else "HUBUNGKAN",
          avatarUrl = if (isSpotifyConnected) spotifyAvatarUrl.ifBlank { null } else null,
          fallbackInitial = spotifyAccountName.firstOrNull()?.uppercaseChar()?.toString(),
          badgeIconRes = R.drawable.ic_spotify,
          badgeTint = colors.inkPrimary,
          isHighlighted = highlightSpotify,
          shape = SonanceStageTokens.shapes.sleeveMirror,
          onClick = { onNavigate("settings/spotify_import") },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    } else {
      Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        AccountSleeveModule(
          modifier = Modifier.weight(1.08f).fillMaxHeight(),
          title = "YouTube Music",
          statusText =
            when {
              isYtmLoggedIn && ytmDisplayName.isNotBlank() -> ytmDisplayName
              isYtmLoggedIn -> "Terhubung"
              else -> "Belum terhubung"
            },
          isConnected = isYtmLoggedIn,
          actionLabel = if (isYtmLoggedIn) "KELOLA" else "HUBUNGKAN",
          avatarUrl = if (isYtmLoggedIn) accountImageUrl else null,
          fallbackInitial = ytmDisplayName.firstOrNull()?.uppercaseChar()?.toString(),
          badgeIconRes = R.drawable.ic_youtube_music,
          badgeTint = Color.Unspecified,
          isHighlighted = highlightYtm,
          shape = SonanceStageTokens.shapes.sleeve,
          onClick = { onNavigate(if (isYtmLoggedIn) "settings/youtube_music" else "login") },
        )

        AccountSleeveModule(
          modifier = Modifier.weight(1f).fillMaxHeight(),
          title = "Spotify",
          statusText =
            when {
              isSpotifyConnected && spotifyAccountName.isNotBlank() -> spotifyAccountName
              isSpotifyConnected -> "Terhubung"
              else -> "Belum terhubung"
            },
          isConnected = isSpotifyConnected,
          actionLabel = if (isSpotifyConnected) "KELOLA" else "HUBUNGKAN",
          avatarUrl = if (isSpotifyConnected) spotifyAvatarUrl.ifBlank { null } else null,
          fallbackInitial = spotifyAccountName.firstOrNull()?.uppercaseChar()?.toString(),
          badgeIconRes = R.drawable.ic_spotify,
          badgeTint = colors.inkPrimary,
          isHighlighted = highlightSpotify,
          shape = SonanceStageTokens.shapes.sleeveMirror,
          onClick = { onNavigate("settings/spotify_import") },
        )
      }
    }
  }
}

@Composable
private fun AccountSleeveModule(
  title: String,
  statusText: String,
  isConnected: Boolean,
  actionLabel: String,
  avatarUrl: String?,
  fallbackInitial: String?,
  @DrawableRes badgeIconRes: Int,
  badgeTint: Color,
  isHighlighted: Boolean,
  shape: Shape,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val haptics = LocalHapticFeedback.current
  val reducedMotion = rememberStageReducedMotion()
  val interactionSource = remember(title) { MutableInteractionSource() }
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isPressed by interactionSource.collectIsPressedAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val scale by
    animateFloatAsState(
      targetValue =
        when {
          isPressed -> 0.96f
          isHovered -> 1.015f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "accountSleeveScale",
    )

  val borderColor =
    when {
      isFocused -> colors.accent
      isHighlighted -> colors.accent
      isHovered -> colors.borderStrong
      else -> colors.border
    }

  val containerBg by
    animateColorAsState(
      targetValue = if (isHovered || isPressed) colors.elevated else colors.sleeve,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "accountSleeveBg",
    )

  Column(
    modifier =
      modifier
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .then(
          if (isFocused) Modifier.border(2.dp, colors.accent, shape).padding(2.dp) else Modifier
        )
        .clip(shape)
        .background(containerBg, shape)
        .border(if (isHighlighted || isHovered) 1.5.dp else 1.dp, borderColor, shape)
        .hoverable(interactionSource)
        .focusable(interactionSource = interactionSource)
        .onPreviewKeyEvent { keyEvent ->
          if (
            keyEvent.type == KeyEventType.KeyUp &&
              (keyEvent.key == Key.Enter || keyEvent.key == Key.Spacebar)
          ) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
        .padding(14.dp),
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.Top,
    ) {
      Surface(
        modifier = Modifier.size(42.dp),
        shape = CircleShape,
        color = colors.elevated,
        border = BorderStroke(1.dp, colors.borderStrong),
      ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
          if (!avatarUrl.isNullOrBlank()) {
            AsyncImage(
              model = avatarUrl,
              contentDescription = title,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          } else if (!fallbackInitial.isNullOrBlank() && isConnected) {
            Text(
              text = fallbackInitial,
              style = SonanceStageTokens.type.sectionTitle,
              color = colors.inkPrimary,
            )
          } else {
            Icon(
              painter = painterResource(badgeIconRes),
              contentDescription = null,
              tint = badgeTint,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }

      Surface(
        shape = SonanceStageTokens.shapes.tag,
        color = if (isConnected) colors.accent.copy(alpha = 0.16f) else colors.tray,
        border =
          BorderStroke(
            1.dp,
            if (isConnected) colors.accent.copy(alpha = 0.5f) else colors.border,
          ),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
        ) {
          if (isConnected) {
            Icon(
              painter = painterResource(R.drawable.check),
              contentDescription = null,
              tint = colors.accent,
              modifier = Modifier.size(11.dp),
            )
          }
          Text(
            text = if (isConnected) "LINKED" else "OFFLINE",
            style = SonanceStageTokens.type.microTag,
            color = if (isConnected) colors.accent else colors.inkMuted,
          )
        }
      }
    }

    Spacer(Modifier.height(10.dp))

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        style = SonanceStageTokens.type.labelStrong,
        color = colors.inkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = statusText,
        style = SonanceStageTokens.type.caption,
        color = if (isConnected) colors.inkSecondary else colors.inkMuted,
        maxLines = 2,
        minLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Spacer(Modifier.height(10.dp))

    Surface(
      shape = SonanceStageTokens.shapes.control,
      color = if (isConnected) colors.elevated else colors.accent,
      border = BorderStroke(1.dp, if (isConnected) colors.borderStrong else colors.accent),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = actionLabel,
          style = SonanceStageTokens.type.microTag,
          color = if (isConnected) colors.inkPrimary else colors.onAccent,
          maxLines = 1,
        )
        Icon(
          painter = painterResource(R.drawable.navigate_next),
          contentDescription = null,
          tint = if (isConnected) colors.inkSecondary else colors.onAccent,
          modifier = Modifier.size(14.dp),
        )
      }
    }
  }
}
