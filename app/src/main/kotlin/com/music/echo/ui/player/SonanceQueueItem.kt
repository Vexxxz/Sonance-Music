package com.music.echo.ui.player

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import echo.music.iad1tya.R
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.ui.component.reactiveTouchLoop
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.utils.makeTimeString

@Composable
fun SonanceNowPlayingDeckCard(
  mediaMetadata: MediaMetadata?,
  isPlaying: Boolean,
  isLiked: Boolean,
  isLocked: Boolean,
  onToggleLike: () -> Unit,
  onToggleLock: () -> Unit,
  onMoreOptions: () -> Unit,
  modifier: Modifier = Modifier
) {
  val palette = LocalSonancePalette.current
  val cardShape = RoundedCornerShape(18.dp)

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(cardShape)
        .background(palette.elevated)
        .border(
          width = 1.dp,
          color = if (isPlaying) palette.accent.copy(alpha = 0.5f) else palette.border,
          shape = cardShape
        )
        .padding(12.dp)
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth()
    ) {
      // Album Artwork with vinyl frame
      Box(
        modifier =
          Modifier.size(54.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.card)
            .border(1.dp, palette.borderHighlight, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
      ) {
        AsyncImage(
          model = mediaMetadata?.thumbnailUrl,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.size(54.dp)
        )
      }

      Spacer(Modifier.width(12.dp))

      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Box(
            modifier =
              Modifier.clip(RoundedCornerShape(4.dp))
                .background(palette.accent.copy(alpha = 0.18f))
                .padding(horizontal = 6.dp, vertical = 2.dp)
          ) {
            Text(
              text = "NOW PLAYING",
              fontSize = 9.sp,
              fontWeight = FontWeight.Bold,
              fontFamily = FontFamily.Monospace,
              color = palette.accent,
              letterSpacing = 1.sp
            )
          }

          if (isPlaying) {
            SonanceMiniWaveVisualizer(accentColor = palette.accent)
          }
        }

        Spacer(Modifier.height(4.dp))

        Text(
          text = mediaMetadata?.title.orEmpty().ifEmpty { "Sonance Studio" },
          fontSize = 15.sp,
          fontWeight = FontWeight.SemiBold,
          color = palette.textHigh,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(2.dp))

        Text(
          text = mediaMetadata?.artists?.joinToString { it.name }.orEmpty().ifEmpty { "Acoustic Stream" },
          fontSize = 12.sp,
          color = palette.textMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      Spacer(Modifier.width(8.dp))

      // Action buttons: Like & Lock
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        IconButton(
          onClick = onToggleLike,
          modifier =
            Modifier.size(36.dp)
              .clip(CircleShape)
              .background(if (isLiked) palette.accent.copy(alpha = 0.15f) else palette.card)
              .border(1.dp, if (isLiked) palette.accent else palette.border, CircleShape)
              .reactiveTouchLoop(accentColor = palette.accent, pressScale = 0.88f)
        ) {
          Icon(
            painter = painterResource(if (isLiked) R.drawable.favorite else R.drawable.favorite_border),
            contentDescription = null,
            tint = if (isLiked) palette.accent else palette.textMedium,
            modifier = Modifier.size(18.dp)
          )
        }

        IconButton(
          onClick = onToggleLock,
          modifier =
            Modifier.size(36.dp)
              .clip(CircleShape)
              .background(if (isLocked) palette.accent.copy(alpha = 0.15f) else palette.card)
              .border(1.dp, if (isLocked) palette.accent else palette.border, CircleShape)
              .reactiveTouchLoop(accentColor = palette.accent, pressScale = 0.88f)
        ) {
          Icon(
            painter = painterResource(if (isLocked) R.drawable.lock else R.drawable.lock_open),
            contentDescription = null,
            tint = if (isLocked) palette.accent else palette.textMedium,
            modifier = Modifier.size(18.dp)
          )
        }

        IconButton(
          onClick = onMoreOptions,
          modifier =
            Modifier.size(36.dp)
              .clip(CircleShape)
              .background(palette.card)
              .border(1.dp, palette.border, CircleShape)
              .reactiveTouchLoop(accentColor = palette.accent, pressScale = 0.88f)
        ) {
          Icon(
            painter = painterResource(R.drawable.more_vert),
            contentDescription = null,
            tint = palette.textMedium,
            modifier = Modifier.size(18.dp)
          )
        }
      }
    }
  }
}

@Composable
fun SonanceQueueTrackItem(
  index: Int,
  mediaMetadata: MediaMetadata,
  isActive: Boolean,
  isPlaying: Boolean,
  isLocked: Boolean,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  onMoreClick: () -> Unit,
  modifier: Modifier = Modifier,
  trailingHandle: @Composable (() -> Unit)? = null
) {
  val palette = LocalSonancePalette.current
  val itemShape = RoundedCornerShape(12.dp)

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(itemShape)
        .background(if (isActive) palette.accent.copy(alpha = 0.12f) else palette.card)
        .border(
          width = 1.dp,
          color = if (isActive) palette.accent.copy(alpha = 0.45f) else palette.border,
          shape = itemShape
        )
        .combinedClickable(
          onClick = onClick,
          onLongClick = onLongClick
        )
        .reactiveTouchLoop(accentColor = palette.accent, pressScale = 0.98f)
        .padding(horizontal = 10.dp, vertical = 8.dp)
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth()
    ) {
      // Track index or mini visualizer
      Box(
        modifier = Modifier.width(28.dp),
        contentAlignment = Alignment.Center
      ) {
        if (isActive && isPlaying) {
          SonanceMiniWaveVisualizer(accentColor = palette.accent)
        } else {
          Text(
            text = String.format("%02d", index + 1),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = FontFamily.Monospace,
            color = if (isActive) palette.accent else palette.textLow
          )
        }
      }

      Spacer(Modifier.width(8.dp))

      // Thumbnail
      Box(
        modifier =
          Modifier.size(42.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(palette.elevated)
            .border(1.dp, palette.border, RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
      ) {
        AsyncImage(
          model = mediaMetadata.thumbnailUrl,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.size(42.dp)
        )
      }

      Spacer(Modifier.width(10.dp))

      // Song Info
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = mediaMetadata.title,
          fontSize = 14.sp,
          fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
          color = if (isActive) palette.accent else palette.textHigh,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(2.dp))

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Text(
            text = mediaMetadata.artists.joinToString { it.name }.ifEmpty { "Unknown Artist" },
            fontSize = 12.sp,
            color = palette.textMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
          )

          if (mediaMetadata.duration > 0) {
            Text(
              text = "•",
              fontSize = 10.sp,
              color = palette.textLow
            )
            Text(
              text = makeTimeString(mediaMetadata.duration * 1000L),
              fontSize = 11.sp,
              fontFamily = FontFamily.Monospace,
              color = palette.textLow
            )
          }
        }
      }

      Spacer(Modifier.width(6.dp))

      // Actions & Drag Handle
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
      ) {
        IconButton(
          onClick = onMoreClick,
          modifier = Modifier.size(32.dp)
        ) {
          Icon(
            painter = painterResource(R.drawable.more_vert),
            contentDescription = null,
            tint = palette.textMedium,
            modifier = Modifier.size(18.dp)
          )
        }

        trailingHandle?.invoke()
      }
    }
  }
}

@Composable
fun SonanceMiniWaveVisualizer(
  accentColor: Color,
  modifier: Modifier = Modifier
) {
  val transition = rememberInfiniteTransition(label = "miniWave")
  val bar1 by transition.animateFloat(
    initialValue = 0.3f,
    targetValue = 1.0f,
    animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    label = "b1"
  )
  val bar2 by transition.animateFloat(
    initialValue = 0.8f,
    targetValue = 0.2f,
    animationSpec = infiniteRepeatable(tween(560, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    label = "b2"
  )
  val bar3 by transition.animateFloat(
    initialValue = 0.4f,
    targetValue = 0.95f,
    animationSpec = infiniteRepeatable(tween(380, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    label = "b3"
  )

  Row(
    verticalAlignment = Alignment.Bottom,
    horizontalArrangement = Arrangement.spacedBy(2.dp),
    modifier = modifier.height(12.dp)
  ) {
    Box(
      Modifier.width(2.5.dp)
        .height((bar1 * 12).dp.coerceAtLeast(3.dp))
        .clip(RoundedCornerShape(1.dp))
        .background(accentColor)
    )
    Box(
      Modifier.width(2.5.dp)
        .height((bar2 * 12).dp.coerceAtLeast(3.dp))
        .clip(RoundedCornerShape(1.dp))
        .background(accentColor)
    )
    Box(
      Modifier.width(2.5.dp)
        .height((bar3 * 12).dp.coerceAtLeast(3.dp))
        .clip(RoundedCornerShape(1.dp))
        .background(accentColor)
    )
  }
}

@Composable
fun SonanceAutomixTrackItem(
  mediaMetadata: MediaMetadata,
  onPlayNext: () -> Unit,
  onAddToQueue: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val palette = LocalSonancePalette.current
  val itemShape = RoundedCornerShape(12.dp)

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(itemShape)
        .background(palette.card)
        .border(1.dp, palette.border, itemShape)
        .combinedClickable(
          onClick = onPlayNext,
          onLongClick = onLongClick
        )
        .reactiveTouchLoop(accentColor = palette.accent, pressScale = 0.98f)
        .padding(horizontal = 10.dp, vertical = 8.dp)
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth()
    ) {
      Box(
        modifier =
          Modifier.size(42.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(palette.elevated)
            .border(1.dp, palette.border, RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
      ) {
        AsyncImage(
          model = mediaMetadata.thumbnailUrl,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.size(42.dp)
        )
      }

      Spacer(Modifier.width(10.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = mediaMetadata.title,
          fontSize = 14.sp,
          fontWeight = FontWeight.SemiBold,
          color = palette.textHigh,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(2.dp))

        Text(
          text = mediaMetadata.artists.joinToString { it.name }.ifEmpty { "Similar Track" },
          fontSize = 12.sp,
          color = palette.textMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      Spacer(Modifier.width(6.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
      ) {
        IconButton(
          onClick = onPlayNext,
          modifier = Modifier.size(32.dp)
        ) {
          Icon(
            painter = painterResource(R.drawable.playlist_play),
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(20.dp)
          )
        }

        IconButton(
          onClick = onAddToQueue,
          modifier = Modifier.size(32.dp)
        ) {
          Icon(
            painter = painterResource(R.drawable.queue_music),
            contentDescription = null,
            tint = palette.textMedium,
            modifier = Modifier.size(18.dp)
          )
        }
      }
    }
  }
}

