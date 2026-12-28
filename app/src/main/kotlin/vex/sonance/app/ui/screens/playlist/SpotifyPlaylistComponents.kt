package vex.sonance.app.ui.screens.playlist

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem as Material3ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import kotlinx.coroutines.launch
import vex.sonance.app.R
import vex.sonance.app.constants.ListThumbnailSize
import vex.sonance.app.constants.ThumbnailCornerRadius
import vex.sonance.app.spotify.SpotifyMapper
import vex.sonance.app.spotify.models.SpotifyTrack
import vex.sonance.app.ui.component.ChartRankNumber
import vex.sonance.app.ui.component.ListItem
import vex.sonance.app.ui.component.Material3MenuGroup
import vex.sonance.app.ui.component.Material3MenuItemData
import vex.sonance.app.ui.component.PlayingIndicator
import vex.sonance.app.ui.menu.YouTubeSongMenu
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.joinByBullet
import vex.sonance.app.utils.listItemShape
import vex.sonance.app.utils.makeTimeString
import vex.sonance.innertube.models.SongItem

private val SpotifyGreen = Color(0xFF1DB954)

internal fun shareTextLink(context: Context, text: String) {
  val intent =
    Intent().apply {
      action = Intent.ACTION_SEND
      type = "text/plain"
      putExtra(Intent.EXTRA_TEXT, text)
    }
  context.startActivity(Intent.createChooser(intent, null))
}

@Composable
internal fun SpotifyPlaylistHeader(
  title: String,
  coverUrl: String?,
  tracks: List<SpotifyTrack>,
  totalCount: Int,
  isPlaylistPlaying: Boolean,
  onPlayClick: () -> Unit,
  onShuffle: () -> Unit,
  onShare: () -> Unit,
  onAddSong: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val colors = SonanceStageTokens.colors
  val totalDurationSec = remember(tracks) { tracks.sumOf { it.durationMs.toLong() } / 1000L }
  val fallbackTrackCover =
    remember(tracks) { tracks.firstOrNull()?.let { SpotifyMapper.getTrackThumbnail(it) } }
  var coverLoadFailed by remember(coverUrl) { mutableStateOf(false) }
  val displayCover =
    if (!coverUrl.isNullOrBlank() && !coverLoadFailed) coverUrl else fallbackTrackCover

  PlaylistSplitSleeveHeader(
    badgeText = "SPOTIFY",
    title = title,
    subtitle =
      buildString {
        if (totalCount > 0) {
          append(pluralStringResource(R.plurals.n_song, totalCount, totalCount))
        }
        if (totalDurationSec > 0) {
          if (isNotEmpty()) append(" • ")
          append(formatHoursMinutes(totalDurationSec))
        }
      },
    badgeColor = SpotifyGreen,
    badgeBgAlpha = 0.15f,
    badgeBorderAlpha = 0.4f,
    modifier = modifier,
    coverContent = {
      if (!displayCover.isNullOrBlank()) {
        AsyncImage(
          model = ImageRequest.Builder(context).data(displayCover).build(),
          contentDescription = title,
          onError = {
            if (displayCover == coverUrl) coverLoadFailed = true
          },
          modifier = Modifier.fillMaxSize(),
          contentScale = ContentScale.Crop,
        )
      } else {
        Icon(
          painter = painterResource(R.drawable.ic_spotify),
          contentDescription = title,
          tint = SpotifyGreen,
          modifier = Modifier.size(44.dp),
        )
      }
    },
    commandDeck = {
      PlaylistCommandDeck(
        onPlay = onPlayClick,
        onShuffle = onShuffle,
        playLabel = stringResource(if (isPlaylistPlaying) R.string.pause else R.string.play),
        playIconRes = if (isPlaylistPlaying) R.drawable.pause else R.drawable.play,
        boldLabels = true,
        withTouchAccent = true,
      ) {
        PlaylistCapsuleButton(onClick = onAddSong, withTouchAccent = true) {
          Icon(
            painter = painterResource(R.drawable.add),
            contentDescription = stringResource(R.string.add_to_playlist),
            modifier = Modifier.size(18.dp),
            tint = colors.inkPrimary,
          )
        }
        PlaylistCapsuleButton(onClick = onShare, withTouchAccent = true) {
          Icon(
            painter = painterResource(R.drawable.share),
            contentDescription = stringResource(R.string.share),
            modifier = Modifier.size(18.dp),
            tint = colors.inkMuted,
          )
        }
      }
    },
  )
}

@Composable
internal fun SpotifyTrackRow(
  track: SpotifyTrack,
  rank: Int,
  index: Int,
  totalCount: Int,
  isRankedChart: Boolean,
  isCurrentSong: Boolean,
  isPlaying: Boolean,
  isResolving: Boolean,
  onClick: () -> Unit,
  onMoreClick: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val coverUrl = SpotifyMapper.getTrackThumbnail(track)
  val durationText = if (track.durationMs > 0) makeTimeString(track.durationMs.toLong()) else null
  val thumbShape = RoundedCornerShape(ThumbnailCornerRadius)

  ListItem(
    title = track.name,
    subtitle = {
      val sub = joinByBullet(track.artists.joinToString(", ") { it.name }, durationText)
      if (sub.isNotBlank()) {
        Text(
          text = sub,
          style = SonanceStageTokens.type.caption,
          color = SonanceStageTokens.colors.inkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    },
    thumbnailContent = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        if (isRankedChart) {
          ChartRankNumber(rank = rank, isHighlighted = isCurrentSong)
          Spacer(Modifier.width(8.dp))
        }
        Box(modifier = Modifier.size(ListThumbnailSize), contentAlignment = Alignment.Center) {
          AsyncImage(
            model = coverUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
              Modifier.fillMaxSize()
                .clip(thumbShape)
                .background(SonanceStageTokens.colors.tray),
          )

          if (isResolving || isCurrentSong) {
            Box(
              modifier =
                Modifier.fillMaxSize().clip(thumbShape).background(Color.Black.copy(alpha = 0.5f)),
              contentAlignment = Alignment.Center,
            ) {
              when {
                isResolving ->
                  CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = Color.White,
                  )
                isPlaying ->
                  PlayingIndicator(color = colors.accent, modifier = Modifier.height(20.dp))
                else ->
                  Icon(
                    painter = painterResource(R.drawable.play),
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(20.dp),
                  )
              }
            }
          }
        }
      }
    },
    trailingContent = {
      IconButton(onClick = onMoreClick) {
        Icon(
          painter = painterResource(R.drawable.more_vert),
          contentDescription = stringResource(R.string.more_options),
          tint = SonanceStageTokens.colors.inkSecondary,
        )
      }
    },
    shape = listItemShape(index, totalCount),
    isActive = isCurrentSong,
    modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
  )
}

/** Bottom-sheet song menu for a Spotify track, delegating to [YouTubeSongMenu] once matched. */
@Composable
internal fun SpotifyTrackMenu(
  track: SpotifyTrack,
  initialSong: SongItem?,
  resolveSong: suspend () -> SongItem?,
  navController: NavController,
  onDismiss: () -> Unit,
) {
  var resolvedSong by remember(track.id) { mutableStateOf(initialSong) }
  var isResolving by remember(track.id) { mutableStateOf(initialSong == null) }

  LaunchedEffect(track.id) {
    if (resolvedSong == null) {
      resolvedSong = resolveSong()
      isResolving = false
    }
  }

  val matchedSong = resolvedSong
  if (matchedSong != null) {
    YouTubeSongMenu(
      song = matchedSong,
      navController = navController,
      onDismiss = onDismiss,
    )
    return
  }

  val context = LocalContext.current
  val coverUrl = SpotifyMapper.getTrackThumbnail(track)
  val durationText = if (track.durationMs > 0) makeTimeString(track.durationMs.toLong()) else null
  val artistText = track.artists.joinToString(", ") { it.name }

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .padding(
          bottom = 12.dp + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()
        )
  ) {
    Material3ListItem(
      headlineContent = {
        Text(
          text = track.name,
          modifier = Modifier.basicMarquee(),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      },
      supportingContent = {
        Text(
          text = joinByBullet(artistText, durationText),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      },
      leadingContent = {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(ListThumbnailSize).clip(RoundedCornerShape(ThumbnailCornerRadius)),
        ) {
          AsyncImage(
            model = coverUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(ThumbnailCornerRadius)),
          )
        }
      },
    )
    Spacer(modifier = Modifier.height(12.dp))
    Material3MenuGroup(
      items =
        listOf(
          Material3MenuItemData(
            title = {
              Text(
                text =
                  if (isResolving) "Memuat opsi lagu..."
                  else "Lagu belum tersedia untuk diputar"
              )
            },
            icon = {
              if (isResolving) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
              } else {
                Icon(painter = painterResource(R.drawable.music_note), contentDescription = null)
              }
            },
            onClick = {},
          ),
          Material3MenuItemData(
            title = { Text(text = stringResource(R.string.share)) },
            description = { Text(text = stringResource(R.string.share_desc)) },
            icon = { Icon(painter = painterResource(R.drawable.share), contentDescription = null) },
            onClick = {
              shareTextLink(context, "${track.name}: https://open.spotify.com/track/${track.id}")
              onDismiss()
            },
          ),
        )
    )
  }
}

@Composable
internal fun AddSongToSpotifyDialog(
  isVisible: Boolean,
  playlistTitle: String,
  onDismiss: () -> Unit,
  onSearch: suspend (String) -> List<SpotifyTrack>,
  onAddTrack: suspend (SpotifyTrack) -> Result<Unit>,
) {
  if (!isVisible) return

  var addingTrackId by remember { mutableStateOf<String?>(null) }
  val coroutineScope = rememberCoroutineScope()
  val context = LocalContext.current

  SongSearchAddDialog(
    playlistTitle = playlistTitle,
    placeholderText = "Cari judul lagu atau artis...",
    emptyQueryHint = "Ketik judul lagu untuk mencari di katalog Spotify.",
    onDismiss = onDismiss,
    onSearch = onSearch,
  ) { tracks, _ ->
    itemsIndexed(tracks) { index, track ->
      val coverUrl = remember(track) { SpotifyMapper.getTrackThumbnail(track) }
      val isAddingThis = addingTrackId == track.id
      val addTrackAction = {
        if (!isAddingThis) {
          addingTrackId = track.id
          coroutineScope.launch {
            val result = onAddTrack(track)
            addingTrackId = null
            val message =
              if (result.isSuccess) "Ditambahkan: ${track.name}" else "Gagal menambahkan ke Spotify"
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
          }
        }
      }

      ListItem(
        title = track.name,
        subtitle = track.artists.joinToString(", ") { it.name },
        thumbnailContent = {
          val thumbModifier =
            Modifier.size(ListThumbnailSize).clip(RoundedCornerShape(ThumbnailCornerRadius))
          if (coverUrl != null) {
            AsyncImage(model = coverUrl, contentDescription = null, modifier = thumbModifier)
          } else {
            Image(
              painter = painterResource(R.drawable.ic_spotify),
              contentDescription = null,
              modifier = thumbModifier,
            )
          }
        },
        trailingContent = {
          if (isAddingThis) {
            CircularProgressIndicator(
              modifier = Modifier.size(24.dp),
              strokeWidth = 2.dp,
              color = SonanceStageTokens.colors.accent,
            )
          } else {
            IconButton(onClick = addTrackAction) {
              Icon(
                painter = painterResource(R.drawable.add),
                contentDescription = "Tambah lagu",
                tint = SonanceStageTokens.colors.accent,
              )
            }
          }
        },
        shape = listItemShape(index = index, count = tracks.size),
        modifier = Modifier.clickable(onClick = addTrackAction),
      )
    }
  }
}
