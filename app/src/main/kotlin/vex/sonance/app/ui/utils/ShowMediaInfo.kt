package vex.sonance.app.ui.utils

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import java.util.Locale
import vex.sonance.app.LocalDatabase
import vex.sonance.app.R
import vex.sonance.app.db.entities.Song
import vex.sonance.app.ui.component.LocalBottomSheetPageState
import vex.sonance.app.ui.component.shimmer.ShimmerHost
import vex.sonance.app.ui.component.shimmer.TextPlaceholder
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.MediaInfo

/**
 * Song metadata and description sheet (strictly separated from technical audio quality info).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ShowMediaInfo(videoId: String) {
  if (videoId.isBlank()) return

  val colors = SonanceStageTokens.colors
  val windowInsets = WindowInsets.systemBars
  var info by remember { mutableStateOf<MediaInfo?>(null) }
  val database = LocalDatabase.current
  var song by remember { mutableStateOf<Song?>(null) }
  var descriptionExpanded by remember { mutableStateOf(false) }
  val context = LocalContext.current
  val sheetState = LocalBottomSheetPageState.current

  LaunchedEffect(videoId) { info = YouTube.getMediaInfo(videoId).getOrNull() }
  LaunchedEffect(videoId) { database.song(videoId).collect { song = it } }

  val unknown = stringResource(R.string.unknown)
  val titleText = song?.title ?: info?.title ?: unknown
  val artistText =
    song?.artists?.takeIf { it.isNotEmpty() }?.joinToString { it.name } ?: info?.author ?: unknown
  val albumTitle = song?.song?.albumName?.takeIf { it.isNotBlank() } ?: song?.album?.title
  val formattedDuration =
    song?.song?.duration?.takeIf { it > 0 }?.let { "%d:%02d".format(it / 60, it % 60) }
  val viewCount = info?.viewCount?.toInt()?.let(::shortNumberFormatter)
  val likeCount = info?.like?.toInt()?.let(::shortNumberFormatter)
  val subscriberCount = info?.subscribers?.takeIf { it.isNotBlank() }

  val rows = buildList {
    add("Judul" to titleText)
    add("Artis" to artistText)
    albumTitle?.let { add("Album" to it) }
    formattedDuration?.let { add("Durasi" to it) }
    add("ID Lagu" to (song?.id ?: videoId))
    viewCount?.let { add("Diputar" to stringResource(R.string.song_info_views_count, it)) }
    likeCount?.let { add("Disukai" to stringResource(R.string.song_info_likes_count, it)) }
    subscriberCount?.let { add("Subscriber" to it) }
  }

  LazyColumn(
    state = rememberLazyListState(),
    modifier =
      Modifier.fillMaxSize()
        .padding(bottom = windowInsets.asPaddingValues().calculateBottomPadding())
        .padding(horizontal = 20.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    item {
      StageSheetTopHeader(
        title = stringResource(R.string.song_info),
        closeLabel = stringResource(R.string.done),
        onClose = { sheetState.dismiss() },
      )
    }

    // Track header (artwork + title + artist + album/duration without dots)
    item {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
      ) {
        val imageUrl = song?.thumbnailUrl ?: "https://i.ytimg.com/vi/$videoId/maxresdefault.jpg"
        AsyncImage(
          model = imageUrl,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier =
            Modifier.size(72.dp)
              .clip(SonanceStageTokens.shapes.sleeveMirror)
              .background(colors.tray)
              .border(1.dp, colors.border, SonanceStageTokens.shapes.sleeveMirror),
        )

        Column(
          verticalArrangement = Arrangement.spacedBy(4.dp),
          modifier = Modifier.weight(1f),
        ) {
          Text(
            text = titleText,
            style = SonanceStageTokens.type.stageHeadline,
            color = colors.inkPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clickable { copyValueToClipboard(context, "Judul", titleText) },
          )
          Text(
            text = artistText,
            style = SonanceStageTokens.type.body,
            color = colors.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clickable { copyValueToClipboard(context, "Artis", artistText) },
          )
          val subMeta = listOfNotNull(albumTitle, formattedDuration).joinToString(", ")
          if (subMeta.isNotBlank()) {
            Text(
              text = subMeta,
              style = SonanceStageTokens.type.caption,
              color = colors.inkMuted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }

    if (song != null || info != null) {
      item {
        StageKeyValueList(
          rows = rows,
          context = context,
        )
      }

      val desc = info?.description?.trim()
      if (info == null || !desc.isNullOrEmpty()) {
        item {
          Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier =
              Modifier.fillMaxWidth()
                .clickable(enabled = !desc.isNullOrEmpty()) {
                  descriptionExpanded = !descriptionExpanded
                },
          ) {
            HorizontalDivider(thickness = 0.6.dp, color = colors.border.copy(alpha = 0.55f))
            Spacer(Modifier.height(4.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Deskripsi",
                style = SonanceStageTokens.type.labelStrong,
                color = colors.inkSecondary,
              )
              if (!desc.isNullOrEmpty() && desc.length > 160) {
                Text(
                  text = if (descriptionExpanded) "Ringkas" else "Selengkapnya",
                  style = SonanceStageTokens.type.caption,
                  color = colors.accent,
                )
              }
            }
            if (info == null) {
              Box(
                modifier = Modifier.fillMaxWidth().height(64.dp),
                contentAlignment = Alignment.Center,
              ) {
                LoadingIndicator()
              }
            } else {
              Text(
                text = desc.orEmpty(),
                style = SonanceStageTokens.type.body,
                color = colors.inkPrimary,
                maxLines = if (descriptionExpanded) Int.MAX_VALUE else 5,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    } else {
      item {
        Box(
          modifier = Modifier.fillMaxWidth().height(120.dp),
          contentAlignment = Alignment.Center,
        ) {
          ShimmerHost {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              repeat(3) { TextPlaceholder() }
            }
          }
        }
      }
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }
  }
}

fun shortNumberFormatter(count: Int): String =
  when {
    count < 1000 -> count.toString()
    count < 1_000_000 -> String.format(Locale.US, "%.1fk", count / 1000.0)
    else -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
  }
