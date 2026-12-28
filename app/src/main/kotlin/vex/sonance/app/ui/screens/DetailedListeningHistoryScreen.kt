/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.ui.component.LocalAlbumsGrid
import vex.sonance.app.ui.component.LocalArtistsGrid
import vex.sonance.app.ui.component.LocalSongsGrid
import vex.sonance.app.ui.component.NavigationTitle
import vex.sonance.app.ui.component.StageTopHeader
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.utils.resize
import vex.sonance.app.utils.joinByBullet
import vex.sonance.app.utils.makeTimeString
import vex.sonance.app.viewmodels.DetailedListeningHistoryViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailedListeningHistoryScreen(
  navController: NavController,
  viewModel: DetailedListeningHistoryViewModel = hiltViewModel(),
) {
  val colors = SonanceStageTokens.colors
  val mostPlayedSongs by viewModel.mostPlayedSongs.collectAsState()
  val mostPlayedArtists by viewModel.mostPlayedArtists.collectAsState()
  val mostPlayedAlbums by viewModel.mostPlayedAlbums.collectAsState()
  val totalPlayTime by viewModel.totalPlayTime.collectAsState()

  val uniqueSongsCount by viewModel.uniqueSongsCount.collectAsState()
  val uniqueArtistsCount by viewModel.uniqueArtistsCount.collectAsState()
  val uniqueAlbumsCount by viewModel.uniqueAlbumsCount.collectAsState()

  val dateStr =
    Instant.ofEpochMilli(viewModel.startTimestamp)
      .atZone(ZoneOffset.UTC)
      .format(DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy"))

  Column(
    modifier =
      Modifier.fillMaxSize()
        .background(colors.canvas)
        .windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal)),
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding =
        PaddingValues(
          bottom =
            LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom).let {
              88.dp
            },
        ),
    ) {
      item {
        StageTopHeader(
          kicker = "Daily Session",
          title = dateStr,
          onBack = { navController.navigateUp() },
          modifier =
            Modifier.windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top))
              .padding(horizontal = 16.dp, vertical = 10.dp),
        )
      }

      item {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .padding(horizontal = 16.dp)
              .clip(SonanceStageTokens.shapes.sleeve)
              .background(colors.tray)
              .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.sleeve)
              .padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          val preciseSec = (totalPlayTime / 1000) % 60
          val preciseMin = (totalPlayTime / (1000 * 60)) % 60
          val preciseHr = (totalPlayTime / (1000 * 60 * 60))
          val detailedTimeStr = buildString {
              if (preciseHr > 0) append("${preciseHr}h ")
              if (preciseMin > 0 || preciseHr > 0) append("${preciseMin}m ")
              append("${preciseSec}s")
            }
            .trim()

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Total listening time",
              style = SonanceStageTokens.type.labelStrong,
              color = colors.inkSecondary,
            )
            Text(
              text = detailedTimeStr,
              style = SonanceStageTokens.type.numericTabular.copy(
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
              ),
              color = colors.accent,
            )
          }

          HorizontalDivider(color = colors.border)

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            HistoryStatColumn(value = "$uniqueSongsCount", label = "Songs")
            HistoryStatColumn(value = "$uniqueArtistsCount", label = "Artists")
            HistoryStatColumn(value = "$uniqueAlbumsCount", label = "Albums")
          }

          val topArtist = mostPlayedArtists.firstOrNull()
          if (topArtist != null) {
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(SonanceStageTokens.shapes.control)
                  .background(colors.sleeve)
                  .border(1.dp, colors.border, SonanceStageTokens.shapes.control)
                  .padding(12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Top Artist",
                style = SonanceStageTokens.type.caption,
                color = colors.inkSecondary,
              )
              Text(
                text = topArtist.artist.name,
                style = SonanceStageTokens.type.labelStrong,
                color = colors.accent,
              )
            }
          }
        }
        Spacer(modifier = Modifier.height(18.dp))
      }

      if (mostPlayedSongs.isNotEmpty()) {
        item {
          NavigationTitle(title = "${mostPlayedSongs.size} Songs")
          LazyRow {
            itemsIndexed(mostPlayedSongs, key = { index, song -> "song_${index}_${song.id}" }) { index, song ->
              LocalSongsGrid(
                title = "${index + 1}. ${song.title}",
                subtitle =
                  joinByBullet(
                    "${song.songCountListened} plays",
                    makeTimeString(song.timeListened ?: 0L),
                  ),
                thumbnailUrl = song.thumbnailUrl,
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
        }
      }

      if (mostPlayedArtists.isNotEmpty()) {
        item {
          NavigationTitle(title = "${mostPlayedArtists.size} Artists")
          LazyRow {
            itemsIndexed(mostPlayedArtists, key = { index, artist -> "artist_${index}_${artist.id}" }) { index, artist ->
              LocalArtistsGrid(
                title = "${index + 1}. ${artist.artist.name}",
                subtitle =
                  joinByBullet(
                    "${artist.songCount} plays",
                    makeTimeString(artist.timeListened?.toLong() ?: 0L),
                  ),
                thumbnailUrl = artist.artist.thumbnailUrl?.resize(544, 544),
              )
            }
          }
        }
      }

      if (mostPlayedAlbums.isNotEmpty()) {
        item {
          NavigationTitle(title = "${mostPlayedAlbums.size} Albums")
          LazyRow {
            itemsIndexed(mostPlayedAlbums, key = { index, album -> "album_${index}_${album.id}" }) { index, album ->
              LocalAlbumsGrid(
                title = "${index + 1}. ${album.album.title}",
                subtitle =
                  joinByBullet(
                    "${album.songCountListened} plays",
                    makeTimeString(album.timeListened ?: 0L),
                  ),
                thumbnailUrl = album.album.thumbnailUrl?.resize(544, 544),
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun HistoryStatColumn(value: String, label: String) {
  val colors = SonanceStageTokens.colors
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      text = value,
      style = SonanceStageTokens.type.numericTabular.copy(
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
      ),
      color = colors.inkPrimary,
    )
    Text(
      text = label,
      style = SonanceStageTokens.type.caption,
      color = colors.inkSecondary,
    )
  }
}
