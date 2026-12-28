package vex.sonance.app.ui.player

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.SystemClock
import android.widget.Toast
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalDownloadUtil
import vex.sonance.app.LocalListenTogetherManager
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.db.entities.SpeedDialItem
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.playback.ExoDownloadService
import vex.sonance.app.playback.queues.YouTubeQueue
import vex.sonance.app.ui.component.BottomSheetState
import vex.sonance.app.ui.component.reactiveTouchLoop
import vex.sonance.app.ui.menu.AddToPlaylistDialog
import vex.sonance.app.ui.menu.ExportTrackSpec
import vex.sonance.app.ui.menu.ReExportConfirmDialog
import vex.sonance.app.ui.menu.rememberAudioExportState
import vex.sonance.app.ui.menu.startAudioExport
import vex.sonance.app.ui.screens.Screens
import vex.sonance.app.ui.theme.LocalSonancePalette
import vex.sonance.app.utils.isLocalMediaId
import vex.sonance.app.utils.shareLocalAudio

private data class QuickMenuAction(
  @DrawableRes val iconRes: Int,
  val title: String,
  val onClick: () -> Unit,
)

/**
 * Main player 3-dot action sheet combining Sonance styling with volume slider, symmetrical quick
 * actions, Equalizer shortcut, and library/social links.
 */
@Composable
fun SonancePlayerMenuSheet(
  mediaMetadata: MediaMetadata?,
  navController: NavController,
  playerBottomSheetState: BottomSheetState,
  onShowDetailsDialog: () -> Unit,
  onShowQualityInfo: (() -> Unit)? = null,
  onDismiss: () -> Unit,
  onShowSleepTimer: (() -> Unit)? = null,
  isQueueLocked: Boolean = false,
  inSelectMode: Boolean = false,
  onClearQueue: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  if (mediaMetadata == null) return
  val context = LocalContext.current
  val database = LocalDatabase.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val listenTogetherManager = LocalListenTogetherManager.current
  val palette = LocalSonancePalette.current
  val coroutineScope = rememberCoroutineScope()

  val isLocalMedia = remember(mediaMetadata.id) { mediaMetadata.id.isLocalMediaId() }
  val isGuest = listenTogetherManager?.isGuestPlaybackRestricted == true

  val currentSong by playerConnection.currentSong.collectAsState(initial = null)
  val isInLibrary = currentSong?.song?.inLibrary != null
  val isPinned by database.speedDialDao.isPinned(mediaMetadata.id).collectAsState(initial = false)
  val download by
    LocalDownloadUtil.current.getDownload(mediaMetadata.id).collectAsState(initial = null)
  val isDownloaded = download?.state == Download.STATE_COMPLETED
  val isDownloading =
    download?.state == Download.STATE_QUEUED || download?.state == Download.STATE_DOWNLOADING

  var showPlaylistDialog by remember { mutableStateOf(false) }

  AddToPlaylistDialog(
    isVisible = showPlaylistDialog,
    songIdsHint = listOf(mediaMetadata.id),
    onGetSong = {
      database.transaction { insert(mediaMetadata) }
      listOf(mediaMetadata.id)
    },
    onDismiss = { showPlaylistDialog = false },
  )

  val exportState =
    rememberAudioExportState(listOf(mediaMetadata.id), singleSongId = mediaMetadata.id)
  val exportTrackSpec =
    remember(mediaMetadata) {
      ExportTrackSpec(
        songId = mediaMetadata.id,
        title = mediaMetadata.title,
        artist = mediaMetadata.artists.joinToString(", ") { it.name },
        album = mediaMetadata.album?.title.orEmpty(),
        artworkUrl = mediaMetadata.thumbnailUrl.orEmpty(),
        durationSeconds = mediaMetadata.duration,
      )
    }
  var showReExportDialog by remember { mutableStateOf(false) }
  ReExportConfirmDialog(
    visible = showReExportDialog,
    onConfirm = {
      showReExportDialog = false
      startAudioExport(
        context = context,
        directoryUri = exportState.directoryUri,
        tracks = listOf(exportTrackSpec),
        dismissOnMissingDir = true,
        dismissOnStart = true,
        onDismiss = onDismiss,
      )
    },
    onDismiss = { showReExportDialog = false },
  )

  val youtubeWatchUrl = "https://music.youtube.com/watch?v=${mediaMetadata.id}"

  val quickActions = buildList {
    if (!isLocalMedia && !isGuest) {
      add(
        QuickMenuAction(
          iconRes = R.drawable.radio,
          title = "Mulai radio",
          onClick = {
            playerConnection.playQueue(YouTubeQueue.radio(mediaMetadata))
            onDismiss()
          },
        )
      )
    }
    add(
      QuickMenuAction(
        iconRes = R.drawable.playlist_add,
        title = "Tambah ke playlist",
        onClick = { showPlaylistDialog = true },
      )
    )
    if (!isLocalMedia) {
      add(
        QuickMenuAction(
          iconRes = R.drawable.link,
          title = "Salin link",
          onClick = {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("url", youtubeWatchUrl))
            Toast.makeText(context, "Link disalin", Toast.LENGTH_SHORT).show()
            onDismiss()
          },
        )
      )
      add(
        QuickMenuAction(
          iconRes = if (isDownloaded) R.drawable.offline else R.drawable.download,
          title =
            when {
              isDownloaded -> "Terunduh"
              isDownloading -> "Mengunduh"
              else -> "Unduh"
            },
          onClick = {
            if (isDownloaded || isDownloading) {
              DownloadService.sendRemoveDownload(
                context,
                ExoDownloadService::class.java,
                mediaMetadata.id,
                false,
              )
            } else {
              database.transaction { insert(mediaMetadata) }
              val downloadRequest =
                DownloadRequest.Builder(mediaMetadata.id, mediaMetadata.id.toUri())
                  .setCustomCacheKey(mediaMetadata.id)
                  .setData(mediaMetadata.title.toByteArray())
                  .build()
              DownloadService.sendAddDownload(
                context,
                ExoDownloadService::class.java,
                downloadRequest,
                false,
              )
            }
            onDismiss()
          },
        )
      )
    }
    add(
      QuickMenuAction(
        iconRes = R.drawable.share,
        title = "Bagikan",
        onClick = {
          if (isLocalMedia) {
            shareLocalAudio(context, mediaMetadata.id, null)
          } else {
            val shareIntent =
              Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, mediaMetadata.title)
                putExtra(Intent.EXTRA_TEXT, youtubeWatchUrl)
              }
            context.startActivity(
              Intent.createChooser(shareIntent, context.getString(R.string.share))
            )
          }
          onDismiss()
        },
      )
    )
    add(
      QuickMenuAction(
        iconRes = R.drawable.bedtime,
        title = "Sleep Timer",
        onClick = {
          if (onShowSleepTimer != null) {
            onShowSleepTimer()
          } else {
            navController.navigate("settings/player") { launchSingleTop = true }
          }
          onDismiss()
        },
      )
    )
  }

  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .padding(top = 4.dp, bottom = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Song header card
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .clip(RoundedCornerShape(18.dp))
          .background(palette.card)
          .border(1.dp, palette.border, RoundedCornerShape(18.dp))
          .padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier.size(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.elevated)
            .border(1.dp, palette.borderHighlight, RoundedCornerShape(12.dp))
      ) {
        AsyncImage(
          model =
            ImageRequest.Builder(context).data(mediaMetadata.thumbnailUrl).crossfade(true).build(),
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }

      Spacer(Modifier.width(12.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = mediaMetadata.title,
          color = palette.textHigh,
          fontSize = 15.5.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
          text =
            mediaMetadata.artists
              .joinToString(", ") { it.name }
              .ifBlank { "Artis tidak diketahui" },
          color = palette.textMedium,
          fontSize = 12.5.sp,
          fontWeight = FontWeight.Medium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(5.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Icon(
            painter =
              painterResource(
                if (isLocalMedia || isDownloaded) R.drawable.offline else R.drawable.music_note
              ),
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(12.dp),
          )
          Text(
            text =
              when {
                isLocalMedia -> "File Lokal"
                isDownloaded -> "Tersimpan Offline"
                else -> "YouTube Music"
              },
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.accent,
          )
        }
      }
    }

    Spacer(Modifier.height(12.dp))

    // Inline Volume Slider
    SonanceVolumeSliderCard()

    Spacer(Modifier.height(12.dp))

    // Symmetrical Quick Action Grid (3 columns per row)
    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      quickActions.chunked(3).forEach { rowItems ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          rowItems.forEach { action ->
            SonanceQuickActionTile(
              iconRes = action.iconRes,
              title = action.title,
              modifier = Modifier.weight(1f),
              onClick = action.onClick,
            )
          }
          repeat(3 - rowItems.size) {
            Spacer(Modifier.weight(1f))
          }
        }
      }
    }

    Spacer(Modifier.height(12.dp))

    // Equalizer & DSP card
    SonanceDspFeatureCard(
      onClick = {
        navController.navigate("settings/equalizer") { launchSingleTop = true }
        playerBottomSheetState.collapseSoft()
        onDismiss()
      }
    )

    Spacer(Modifier.height(12.dp))

    // Secondary Navigation, Library & Social Group
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .clip(RoundedCornerShape(18.dp))
          .background(palette.card)
          .border(1.dp, palette.border, RoundedCornerShape(18.dp))
    ) {
      val primaryArtist = mediaMetadata.artists.firstOrNull { it.id != null }
      val album = mediaMetadata.album
      val rows =
        buildList<@Composable () -> Unit> {
          if (primaryArtist != null) {
            add {
              SonanceMenuRow(
                iconRes = R.drawable.artist,
                title = "Lihat artis",
                subtitle = primaryArtist.name,
                onClick = {
                  navController.navigate("artist/${primaryArtist.id}")
                  playerBottomSheetState.collapseSoft()
                  onDismiss()
                },
              )
            }
          }
          if (album != null) {
            add {
              SonanceMenuRow(
                iconRes = R.drawable.album,
                title = "Lihat album",
                subtitle = album.title,
                onClick = {
                  navController.navigate("album/${album.id}")
                  playerBottomSheetState.collapseSoft()
                  onDismiss()
                },
              )
            }
          }
          add {
            SonanceMenuRow(
              iconRes = if (isInLibrary) R.drawable.library_add_check else R.drawable.library_add,
              title = if (isInLibrary) "Hapus dari pustaka" else "Tambah ke pustaka",
              subtitle =
                if (isInLibrary) "Sudah tersimpan di koleksi lagu"
                else "Simpan lagu ke koleksi pustaka",
              onClick = {
                playerConnection.toggleLibrary()
                onDismiss()
              },
            )
          }
          add {
            SonanceMenuRow(
              iconRes = if (isPinned) R.drawable.remove else R.drawable.add,
              title = if (isPinned) "Lepas dari speed dial" else "Sematkan ke speed dial",
              subtitle = "Akses cepat dari beranda",
              onClick = {
                coroutineScope.launch(Dispatchers.IO) {
                  if (isPinned) {
                    database.speedDialDao.delete(mediaMetadata.id)
                  } else {
                    database.speedDialDao.insert(
                      SpeedDialItem(
                        id = mediaMetadata.id,
                        title = mediaMetadata.title,
                        subtitle = mediaMetadata.artists.joinToString(", ") { it.name },
                        thumbnailUrl = mediaMetadata.thumbnailUrl,
                        type = "SONG",
                        explicit = mediaMetadata.explicit,
                      )
                    )
                  }
                }
                onDismiss()
              },
            )
          }
          add {
            SonanceMenuRow(
              iconRes = R.drawable.group,
              title = "Dengar bersama",
              subtitle = "Buat atau gabung sesi dengar bareng teman",
              onClick = {
                navController.navigate(Screens.ListenTogether.route) { launchSingleTop = true }
                playerBottomSheetState.collapseSoft()
                onDismiss()
              },
            )
          }
          if (exportState.enabled) {
            add {
              val exportTitle =
                when {
                  exportState.isExporting -> {
                    val baseText = stringResource(R.string.exporting)
                    val pct = exportState.singleTrackProgress
                    if (pct != null) "$baseText · $pct%" else baseText
                  }
                  exportState.isExported -> stringResource(R.string.action_exported)
                  else -> stringResource(R.string.action_export)
                }
              SonanceMenuRow(
                iconRes = if (exportState.isExported) R.drawable.folder_managed else R.drawable.file_export,
                title = exportTitle,
                subtitle = stringResource(R.string.export_desc),
                onClick = {
                  when {
                    exportState.isExporting -> Unit
                    exportState.isExported -> showReExportDialog = true
                    else ->
                      startAudioExport(
                        context = context,
                        directoryUri = exportState.directoryUri,
                        tracks = listOf(exportTrackSpec),
                        dismissOnMissingDir = true,
                        dismissOnStart = true,
                        onDismiss = onDismiss,
                      )
                  }
                },
              )
            }
          }
          add {
            SonanceMenuRow(
              iconRes = R.drawable.info,
              title = "Info lagu",
              subtitle = "Judul, artis, album, dan deskripsi",
              onClick = {
                onShowDetailsDialog()
                onDismiss()
              },
            )
          }
          if (onShowQualityInfo != null) {
            add {
              SonanceMenuRow(
                iconRes = R.drawable.graphic_eq,
                title = "Info kualitas audio",
                subtitle = "Format audio, bitrate, sample rate, dan output",
                onClick = {
                  onShowQualityInfo()
                  onDismiss()
                },
              )
            }
          }
          if (onClearQueue != null) {
            add {
              SonanceMenuRow(
                iconRes = R.drawable.delete,
                title = "Bersihkan antrean",
                subtitle = "Hapus semua lagu di sesi antrean saat ini",
                tintColor = Color(0xFFEF4444),
                onClick = {
                  onClearQueue()
                  onDismiss()
                },
              )
            }
          }
        }

      rows.forEachIndexed { index, renderRow ->
        renderRow()
        if (index < rows.lastIndex) {
          HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            thickness = 0.5.dp,
            color = palette.border,
          )
        }
      }
    }

    Spacer(Modifier.height(12.dp))
  }
}

@Composable
private fun SonanceVolumeSliderCard(modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val palette = LocalSonancePalette.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
  val castHandler = playerConnection.service.castConnectionHandler
  val isCasting by castHandler?.isCasting?.collectAsState() ?: remember { mutableStateOf(false) }
  val castVolume by
    castHandler?.castVolume?.collectAsState() ?: remember { mutableFloatStateOf(1f) }
  val castDeviceName by
    castHandler?.castDeviceName?.collectAsState() ?: remember { mutableStateOf(null) }

  val effectiveMax =
    if (isCasting) 100
    else audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
  var currentVolume by remember {
    mutableFloatStateOf(
      if (isCasting) castVolume * 100f
      else audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
    )
  }
  var isUserDragging by remember { mutableStateOf(false) }
  var lastCastSend by remember { mutableLongStateOf(0L) }
  val isCastingUpdated by rememberUpdatedState(isCasting)

  LaunchedEffect(isCasting) {
    if (!isUserDragging) {
      currentVolume =
        if (isCasting) castVolume * 100f
        else audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
    }
  }

  LaunchedEffect(castVolume, isCasting) {
    if (isCasting && !isUserDragging) {
      currentVolume = castVolume * 100f
    }
  }

  DisposableEffect(context) {
    val receiver =
      object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
          if (intent.action == "android.media.VOLUME_CHANGED_ACTION") {
            val streamType = intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1)
            if (streamType == AudioManager.STREAM_MUSIC && !isUserDragging && !isCastingUpdated) {
              currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
            }
          }
        }
      }
    context.registerReceiver(receiver, IntentFilter("android.media.VOLUME_CHANGED_ACTION"))
    onDispose {
      try {
        context.unregisterReceiver(receiver)
      } catch (_: IllegalArgumentException) {}
    }
  }

  val percent = ((currentVolume / effectiveMax.toFloat()) * 100f).toInt().coerceIn(0, 100)

  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .background(palette.card)
        .border(1.dp, palette.border, RoundedCornerShape(18.dp))
        .padding(horizontal = 14.dp, vertical = 10.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text =
          if (isCasting && !castDeviceName.isNullOrBlank()) "Volume ($castDeviceName)"
          else "Volume",
        fontSize = 11.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = palette.textMedium,
      )
      Text(
        text = "$percent%",
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Bold,
        color = palette.accent,
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        painter =
          painterResource(if (percent == 0) R.drawable.volume_off else R.drawable.volume_down),
        contentDescription = null,
        tint = palette.textMedium,
        modifier = Modifier.size(18.dp),
      )

      Slider(
        value = currentVolume.coerceIn(0f, effectiveMax.toFloat()),
        onValueChange = { next ->
          isUserDragging = true
          currentVolume = next
          if (isCasting) {
            val now = SystemClock.elapsedRealtime()
            if (now - lastCastSend > 200L) {
              castHandler?.setVolume(next / 100f)
              lastCastSend = now
            }
          } else {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next.toInt(), 0)
          }
        },
        onValueChangeFinished = {
          isUserDragging = false
          if (isCasting) {
            castHandler?.setVolume(currentVolume / 100f)
            lastCastSend = SystemClock.elapsedRealtime()
          }
        },
        valueRange = 0f..effectiveMax.toFloat(),
        colors =
          SliderDefaults.colors(
            thumbColor = palette.accent,
            activeTrackColor = palette.accent,
            inactiveTrackColor = palette.border,
          ),
        modifier = Modifier.weight(1f),
      )

      Icon(
        painter = painterResource(R.drawable.volume_up),
        contentDescription = null,
        tint = palette.textMedium,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@Composable
private fun SonanceDspFeatureCard(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalSonancePalette.current
  val transition = rememberInfiniteTransition(label = "DspEqTransition")
  val bar1 by
    transition.animateFloat(
      initialValue = 0.3f,
      targetValue = 0.95f,
      animationSpec = infiniteRepeatable(tween(450, easing = LinearEasing), RepeatMode.Reverse),
      label = "bar1",
    )
  val bar2 by
    transition.animateFloat(
      initialValue = 0.85f,
      targetValue = 0.25f,
      animationSpec = infiniteRepeatable(tween(600, easing = LinearEasing), RepeatMode.Reverse),
      label = "bar2",
    )
  val bar3 by
    transition.animateFloat(
      initialValue = 0.4f,
      targetValue = 1.0f,
      animationSpec = infiniteRepeatable(tween(380, easing = LinearEasing), RepeatMode.Reverse),
      label = "bar3",
    )
  val bar4 by
    transition.animateFloat(
      initialValue = 0.9f,
      targetValue = 0.35f,
      animationSpec = infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse),
      label = "bar4",
    )

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .background(palette.elevated)
        .border(1.dp, palette.borderHighlight, RoundedCornerShape(18.dp))
        .reactiveTouchLoop(accentColor = palette.accent, pressScale = 0.96f)
        .clickable(onClick = onClick)
        .padding(14.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      modifier =
        Modifier.size(42.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(palette.accent.copy(alpha = 0.14f))
          .border(1.dp, palette.accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
          .padding(horizontal = 8.dp, vertical = 7.dp),
      verticalAlignment = Alignment.Bottom,
      horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      listOf(bar1, bar2, bar3, bar4).forEach { barHeight ->
        Box(
          Modifier.width(4.dp)
            .height((22 * barHeight).dp)
            .clip(CircleShape)
            .background(palette.accent)
        )
      }
    }

    Spacer(Modifier.width(12.dp))

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = "Equalizer & DSP",
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        color = palette.textHigh,
      )
      Spacer(Modifier.height(2.dp))
      Text(
        text = "Atur EQ, bass boost, dan efek audio",
        fontSize = 12.sp,
        color = palette.textMedium,
      )
    }

    Icon(
      painter = painterResource(R.drawable.navigate_next),
      contentDescription = null,
      tint = palette.accent,
      modifier = Modifier.size(20.dp),
    )
  }
}

@Composable
private fun SonanceQuickActionTile(
  @DrawableRes iconRes: Int,
  title: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  val palette = LocalSonancePalette.current
  Column(
    modifier =
      modifier
        .height(82.dp)
        .clip(RoundedCornerShape(16.dp))
        .background(palette.elevated)
        .border(1.dp, palette.border, RoundedCornerShape(16.dp))
        .reactiveTouchLoop(accentColor = palette.accent, pressScale = 0.95f)
        .clickable(onClick = onClick)
        .padding(horizontal = 8.dp, vertical = 10.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Icon(
      painter = painterResource(iconRes),
      contentDescription = title,
      tint = palette.accent,
      modifier = Modifier.size(22.dp),
    )
    Spacer(Modifier.height(6.dp))
    Text(
      text = title,
      color = palette.textHigh,
      fontSize = 11.5.sp,
      fontWeight = FontWeight.SemiBold,
      textAlign = TextAlign.Center,
      lineHeight = 14.sp,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun SonanceMenuRow(
  @DrawableRes iconRes: Int,
  title: String,
  subtitle: String? = null,
  tintColor: Color? = null,
  onClick: () -> Unit,
) {
  val palette = LocalSonancePalette.current
  val resolvedTint = tintColor ?: palette.accent

  Row(
    modifier =
      Modifier.fillMaxWidth()
        .reactiveTouchLoop(accentColor = palette.accent, pressScale = 0.98f)
        .clickable(onClick = onClick)
        .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier =
        Modifier.size(36.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(resolvedTint.copy(alpha = 0.12f))
          .border(1.dp, resolvedTint.copy(alpha = 0.25f), RoundedCornerShape(10.dp)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        tint = resolvedTint,
        modifier = Modifier.size(19.dp),
      )
    }

    Spacer(Modifier.width(12.dp))

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        color = tintColor ?: palette.textHigh,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
      )
      if (subtitle != null) {
        Spacer(Modifier.height(1.dp))
        Text(
          text = subtitle,
          color = palette.textMedium,
          fontSize = 11.5.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    Icon(
      painter = painterResource(R.drawable.navigate_next),
      contentDescription = null,
      tint = palette.textLow,
      modifier = Modifier.size(18.dp),
    )
  }
}
