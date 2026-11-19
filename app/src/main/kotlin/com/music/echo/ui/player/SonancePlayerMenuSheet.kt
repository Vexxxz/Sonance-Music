package com.music.echo.ui.player

import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalDownloadUtil
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.playback.ExoDownloadService
import echo.music.iad1tya.ui.component.BottomSheetState
import echo.music.iad1tya.ui.component.reactiveTouchLoop
import echo.music.iad1tya.ui.menu.AddToPlaylistDialog
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.ui.theme.SonanceColors
import echo.music.iad1tya.ui.theme.SonanceShapes

/**
 * Sonance Bespoke Studio Action Deck (3-Dots Master Control)
 * Audiophile hardware aesthetics with living EQ visualizer and reactive tactile response.
 * Strictly complies with Anti-Slop R-02 (zero em dashes).
 */
@Composable
fun SonancePlayerMenuSheet(
  mediaMetadata: MediaMetadata?,
  navController: NavController,
  playerBottomSheetState: BottomSheetState,
  onShowDetailsDialog: () -> Unit,
  onDismiss: () -> Unit,
  onShowSleepTimer: (() -> Unit)? = null,
  isQueueLocked: Boolean = false,
  inSelectMode: Boolean = false,
  onClearQueue: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  if (mediaMetadata == null) return
  val context = LocalContext.current
  val database = LocalDatabase.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val palette = LocalSonancePalette.current

  val download by LocalDownloadUtil.current.getDownload(mediaMetadata.id).collectAsState(initial = null)
  val isDownloaded = download?.state == Download.STATE_COMPLETED
  var showPlaylistDialog by remember { mutableStateOf(false) }

  AddToPlaylistDialog(
    isVisible = showPlaylistDialog,
    onGetSong = {
      database.transaction { insert(mediaMetadata) }
      listOf(mediaMetadata.id)
    },
    onDismiss = { showPlaylistDialog = false }
  )

  Column(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
      .background(palette.surface)
      .border(
        width = 1.dp,
        color = palette.border,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
      )
      .navigationBarsPadding()
      .padding(horizontal = 20.dp, vertical = 14.dp)
      .verticalScroll(rememberScrollState()),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    // Top drag handle with optical glow dot
    Box(
      modifier = Modifier
        .width(42.dp)
        .height(4.dp)
        .clip(CircleShape)
        .background(palette.border)
    )

    Spacer(Modifier.height(18.dp))

    // Studio Master Header Card
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .background(palette.card)
        .border(1.dp, palette.border, RoundedCornerShape(20.dp))
        .padding(14.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      // Album Art with vinyl edge framing
      Box(
        modifier = Modifier
          .size(62.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(palette.elevated)
          .border(1.dp, palette.borderHighlight, RoundedCornerShape(14.dp))
      ) {
        AsyncImage(
          model = ImageRequest.Builder(context)
            .data(mediaMetadata.thumbnailUrl)
            .crossfade(true)
            .build(),
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize()
        )
      }

      Spacer(Modifier.width(14.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = mediaMetadata.title,
          color = palette.textHigh,
          fontSize = 16.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
          text = mediaMetadata.artists.joinToString(", ") { it.name },
          color = palette.textMedium,
          fontSize = 13.sp,
          fontWeight = FontWeight.Medium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(6.dp))
        // Audio Master Telemetry Ribbon
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Box(
            modifier = Modifier
              .size(6.dp)
              .clip(CircleShape)
              .background(palette.accent)
          )
          Text(
            text = "AUDIO MASTER PROVENANCE",
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.2.sp,
            color = palette.accent
          )
        }
      }
    }

    Spacer(Modifier.height(16.dp))

    // Section 1: Equalizer & DSP Studio Feature Card (with animated visualizer)
    SonanceDspFeatureCard(
      onClick = {
        navController.navigate("settings/equalizer") { launchSingleTop = true }
        playerBottomSheetState.collapseSoft()
        onDismiss()
      }
    )

    Spacer(Modifier.height(14.dp))

    // Section 2: Quick Action Matrix (2x2 Grid)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      SonanceQuickActionCard(
        iconRes = R.drawable.playlist_add,
        title = "Playlist",
        subtitle = "Save to vault",
        modifier = Modifier.weight(1f),
        onClick = { showPlaylistDialog = true }
      )

      SonanceQuickActionCard(
        iconRes = if (isDownloaded) R.drawable.offline else R.drawable.download,
        title = if (isDownloaded) "Downloaded" else "Download",
        subtitle = if (isDownloaded) "Saved locally" else "Offline cache",
        modifier = Modifier.weight(1f),
        onClick = {
          when (download?.state) {
            Download.STATE_COMPLETED,
            Download.STATE_QUEUED,
            Download.STATE_DOWNLOADING -> {
              DownloadService.sendRemoveDownload(
                context,
                ExoDownloadService::class.java,
                mediaMetadata.id,
                false
              )
            }
            else -> {
              database.transaction { insert(mediaMetadata) }
              val downloadRequest = DownloadRequest.Builder(mediaMetadata.id, mediaMetadata.id.toUri())
                .setCustomCacheKey(mediaMetadata.id)
                .setData(mediaMetadata.title.toByteArray())
                .build()
              DownloadService.sendAddDownload(
                context,
                ExoDownloadService::class.java,
                downloadRequest,
                false
              )
            }
          }
          onDismiss()
        }
      )
    }

    Spacer(Modifier.height(10.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      SonanceQuickActionCard(
        iconRes = R.drawable.share,
        title = "Share",
        subtitle = "Audio link",
        modifier = Modifier.weight(1f),
        onClick = {
          val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, mediaMetadata.title)
            putExtra(
              Intent.EXTRA_TEXT,
              "https://music.youtube.com/watch?v=${mediaMetadata.id}"
            )
          }
          context.startActivity(Intent.createChooser(shareIntent, context.getString(R.string.share)))
          onDismiss()
        }
      )

      SonanceQuickActionCard(
        iconRes = R.drawable.bedtime,
        title = "Sleep Timer",
        subtitle = "Auto stop",
        modifier = Modifier.weight(1f),
        onClick = {
          if (onShowSleepTimer != null) {
            onShowSleepTimer()
          } else {
            navController.navigate("settings/player") { launchSingleTop = true }
          }
          onDismiss()
        }
      )
    }

    Spacer(Modifier.height(16.dp))

    // Section 3: Technical Specs & Provenance Deck
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .background(palette.card)
        .border(1.dp, palette.border, RoundedCornerShape(20.dp))
    ) {
      SonanceMenuRow(
        iconRes = R.drawable.info,
        title = "Technical Telemetry",
        subtitle = "Format, sample rate, bit-depth and codec specs",
        onClick = {
          onShowDetailsDialog()
          onDismiss()
        }
      )

      val album = mediaMetadata.album
      if (album != null) {
        SonanceMenuRow(
          iconRes = R.drawable.album,
          title = "View Album",
          subtitle = album.title,
          onClick = {
            navController.navigate("album/${album.id}")
            playerBottomSheetState.collapseSoft()
            onDismiss()
          }
        )
      }

      val primaryArtist = mediaMetadata.artists.firstOrNull { it.id != null }
      if (primaryArtist != null) {
        SonanceMenuRow(
          iconRes = R.drawable.artist,
          title = "View Artist",
          subtitle = primaryArtist.name,
          onClick = {
            navController.navigate("artist/${primaryArtist.id}")
            playerBottomSheetState.collapseSoft()
            onDismiss()
          }
        )
      }

      if (onClearQueue != null) {
        SonanceMenuRow(
          iconRes = R.drawable.delete,
          title = "Clear Queue",
          subtitle = "Remove all tracks from current session",
          tintColor = Color(0xFFEF4444),
          onClick = {
            onClearQueue()
            onDismiss()
          }
        )
      }
    }

    Spacer(Modifier.height(16.dp))
  }
}

/**
 * Animated Equalizer / DSP Studio Card with pulsing visualizer bars
 */
@Composable
private fun SonanceDspFeatureCard(
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val palette = LocalSonancePalette.current
  val transition = rememberInfiniteTransition(label = "DspEqTransition")
  val bar1 by transition.animateFloat(
    initialValue = 0.3f, targetValue = 0.95f,
    animationSpec = infiniteRepeatable(tween(450, easing = LinearEasing), RepeatMode.Reverse),
    label = "bar1"
  )
  val bar2 by transition.animateFloat(
    initialValue = 0.85f, targetValue = 0.25f,
    animationSpec = infiniteRepeatable(tween(600, easing = LinearEasing), RepeatMode.Reverse),
    label = "bar2"
  )
  val bar3 by transition.animateFloat(
    initialValue = 0.4f, targetValue = 1.0f,
    animationSpec = infiniteRepeatable(tween(380, easing = LinearEasing), RepeatMode.Reverse),
    label = "bar3"
  )
  val bar4 by transition.animateFloat(
    initialValue = 0.9f, targetValue = 0.35f,
    animationSpec = infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse),
    label = "bar4"
  )

  Row(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(18.dp))
      .background(palette.elevated)
      .border(1.dp, palette.borderHighlight, RoundedCornerShape(18.dp))
      .reactiveTouchLoop(accentColor = palette.accent, pressScale = 0.96f)
      .clickable(onClick = onClick)
      .padding(14.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    // Mini visualizer box
    Row(
      modifier = Modifier
        .size(44.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(palette.accent.copy(alpha = 0.14f))
        .border(1.dp, palette.accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
        .padding(horizontal = 9.dp, vertical = 8.dp),
      verticalAlignment = Alignment.Bottom,
      horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
      Box(Modifier.width(4.dp).height((24 * bar1).dp).clip(CircleShape).background(palette.accent))
      Box(Modifier.width(4.dp).height((24 * bar2).dp).clip(CircleShape).background(palette.accent))
      Box(Modifier.width(4.dp).height((24 * bar3).dp).clip(CircleShape).background(palette.accent))
      Box(Modifier.width(4.dp).height((24 * bar4).dp).clip(CircleShape).background(palette.accent))
    }

    Spacer(Modifier.width(14.dp))

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = "Equalizer & DSP Studio",
        fontSize = 14.5.sp,
        fontWeight = FontWeight.Bold,
        color = palette.textHigh
      )
      Spacer(Modifier.height(2.dp))
      Text(
        text = "Acoustic spatializer and profile tuning",
        fontSize = 12.sp,
        color = palette.textMedium
      )
    }

    Icon(
      painter = painterResource(R.drawable.navigate_next),
      contentDescription = null,
      tint = palette.accent,
      modifier = Modifier.size(20.dp)
    )
  }
}

@Composable
private fun SonanceQuickActionCard(
  @DrawableRes iconRes: Int,
  title: String,
  subtitle: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit
) {
  val palette = LocalSonancePalette.current
  Box(
    modifier = modifier
      .clip(RoundedCornerShape(16.dp))
      .background(palette.elevated)
      .border(1.dp, palette.border, RoundedCornerShape(16.dp))
      .reactiveTouchLoop(accentColor = palette.accent, pressScale = 0.95f)
      .clickable(onClick = onClick)
      .padding(vertical = 12.dp, horizontal = 12.dp)
  ) {
    Column {
      Icon(
        painter = painterResource(iconRes),
        contentDescription = title,
        tint = palette.accent,
        modifier = Modifier.size(22.dp)
      )
      Spacer(Modifier.height(10.dp))
      Text(
        text = title,
        color = palette.textHigh,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Spacer(Modifier.height(2.dp))
      Text(
        text = subtitle,
        color = palette.textMedium,
        fontSize = 11.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun SonanceMenuRow(
  @DrawableRes iconRes: Int,
  title: String,
  subtitle: String? = null,
  tintColor: Color? = null,
  onClick: () -> Unit
) {
  val palette = LocalSonancePalette.current
  val resolvedTint = tintColor ?: palette.accent

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .reactiveTouchLoop(accentColor = palette.accent, pressScale = 0.98f)
      .clickable(onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 14.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Box(
      modifier = Modifier
        .size(38.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(resolvedTint.copy(alpha = 0.12f))
        .border(1.dp, resolvedTint.copy(alpha = 0.25f), RoundedCornerShape(10.dp)),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        tint = resolvedTint,
        modifier = Modifier.size(20.dp)
      )
    }

    Spacer(Modifier.width(14.dp))

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        color = tintColor ?: palette.textHigh,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold
      )
      if (subtitle != null) {
        Spacer(Modifier.height(2.dp))
        Text(
          text = subtitle,
          color = palette.textMedium,
          fontSize = 12.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }

    Icon(
      painter = painterResource(R.drawable.navigate_next),
      contentDescription = null,
      tint = palette.textLow,
      modifier = Modifier.size(18.dp)
    )
  }
}
