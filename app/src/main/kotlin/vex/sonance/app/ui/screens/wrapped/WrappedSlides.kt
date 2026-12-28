package vex.sonance.app.ui.screens.wrapped

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import vex.sonance.app.R
import vex.sonance.app.db.entities.Song

@Composable
internal fun IntroSlideSpotify(
  data: WrappedData,
  theme: SpotifySlideTheme,
  onStartClick: () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxSize(),
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    Column {
      SlideSectionTag("YOUR ${data.yearLabel.uppercase()} REWIND", theme)
      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = "THE MUSIC\nTHAT DEFINED\nYOUR YEAR.",
        style =
          MaterialTheme.typography.displayMedium.copy(
            fontWeight = FontWeight.Black,
            fontSize = 46.sp,
            lineHeight = 48.sp,
            letterSpacing = (-2).sp,
          ),
        color = theme.headline,
      )
    }

    Box(
      modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
      contentAlignment = Alignment.Center,
    ) {
      Box(
        modifier =
          Modifier.size(240.dp)
            .offset(x = 12.dp, y = 12.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(theme.label)
      )
      WrappedHeroArtworkCard(
        imageUrl = data.topSong?.thumbnailUrl,
        contentDescription = null,
        fallbackIconRes = R.drawable.ic_launcher_nobg,
        theme = theme,
        cornerRadius = 16.dp,
        isBrandLogoFallback = true,
      )
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
      Text(
        text =
          "Every beat, replay, and late-night obsession that soundtracked your life on Sonance.",
        style =
          MaterialTheme.typography.bodyLarge.copy(
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 22.sp,
          ),
        color = theme.bodyText,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        SpotifyStatPill("${data.totalMinutes} MINS", theme)
        SpotifyStatPill("${data.uniqueSongsCount} SONGS", theme)
        SpotifyStatPill("${data.uniqueArtistsCount} ARTISTS", theme)
      }

      Button(
        onClick = onStartClick,
        shape = RoundedCornerShape(28.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = theme.label,
            contentColor = theme.background,
          ),
        modifier = Modifier.fillMaxWidth().height(52.dp),
      ) {
        Text(
          text = "START YOUR REPLAY",
          style =
            MaterialTheme.typography.labelLarge.copy(
              fontWeight = FontWeight.Black,
              letterSpacing = 1.2.sp,
              fontSize = 13.sp,
            ),
        )
      }
    }
  }
}

@Composable
internal fun MinutesSlideSpotify(data: WrappedData, theme: SpotifySlideTheme) {
  val formattedHours = String.format(Locale.US, "%.1f", data.totalMinutes / 60.0)
  Column(
    modifier = Modifier.fillMaxSize(),
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    Column {
      SlideSectionTag("TOTAL LISTENING TIME", theme)
      Spacer(modifier = Modifier.height(14.dp))
      Text(
        text = "${data.totalMinutes}",
        style =
          MaterialTheme.typography.displayLarge.copy(
            fontWeight = FontWeight.Black,
            fontSize = 92.sp,
            lineHeight = 92.sp,
            letterSpacing = (-4).sp,
          ),
        color = theme.headline,
      )
      Text(
        text = "MINUTES",
        style =
          MaterialTheme.typography.headlineMedium.copy(
            fontWeight = FontWeight.Black,
            fontSize = 32.sp,
            letterSpacing = 3.sp,
          ),
        color = theme.headline,
      )
    }

    Text(
      text =
        "You spent ${data.totalMinutes} minutes listening to music this year. That's $formattedHours hours of soundtracking your everyday life.",
      style =
        MaterialTheme.typography.bodyLarge.copy(
          fontSize = 20.sp,
          fontWeight = FontWeight.SemiBold,
          lineHeight = 28.sp,
        ),
      color = theme.bodyText,
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      MinutesBentoTile(
        headline = "${data.totalMinutes / 60} HOURS",
        caption = "Total Airtime",
        theme = theme,
        modifier = Modifier.weight(1f),
      )
      MinutesBentoTile(
        headline = if (data.totalMinutes > 3000) "Top 5%" else "Explorer",
        caption = "Listener Tier",
        theme = theme,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun MinutesBentoTile(
  headline: String,
  caption: String,
  theme: SpotifySlideTheme,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .clip(RoundedCornerShape(16.dp))
        .background(theme.headline.copy(alpha = 0.08f))
        .padding(16.dp)
  ) {
    Column {
      Text(
        text = headline,
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
        color = theme.headline,
      )
      Text(
        text = caption,
        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
        color = theme.bodyText,
      )
    }
  }
}

@Composable
internal fun ExplorationSlideSpotify(data: WrappedData, theme: SpotifySlideTheme) {
  Column(
    modifier = Modifier.fillMaxSize(),
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    Column {
      SlideSectionTag("HORIZONS EXPLORED", theme)
      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = "You couldn't\nbe fenced in.",
        style =
          MaterialTheme.typography.displayMedium.copy(
            fontWeight = FontWeight.Black,
            fontSize = 46.sp,
            lineHeight = 48.sp,
            letterSpacing = (-2).sp,
          ),
        color = theme.headline,
      )
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
      ExplorationStatBlock(
        count = data.uniqueSongsCount,
        label = "DIFFERENT SONGS PLAYED",
        theme = theme,
      )
      ExplorationStatBlock(
        count = data.uniqueArtistsCount,
        label = "DISTINCT ARTISTS DISCOVERED",
        theme = theme,
      )
    }

    Text(
      text = "From familiar favorites to fresh discoveries, your library had zero boundaries.",
      style =
        MaterialTheme.typography.bodyLarge.copy(
          fontSize = 17.sp,
          fontWeight = FontWeight.Medium,
          lineHeight = 24.sp,
        ),
      color = theme.bodyText,
    )
  }
}

@Composable
private fun ExplorationStatBlock(
  count: Int,
  label: String,
  theme: SpotifySlideTheme,
) {
  Box(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .background(theme.cardSurface)
        .padding(20.dp)
  ) {
    Column {
      Text(
        text = "$count",
        style =
          MaterialTheme.typography.displaySmall.copy(
            fontWeight = FontWeight.Black,
            fontSize = 58.sp,
            lineHeight = 58.sp,
            letterSpacing = (-2).sp,
          ),
        color = theme.headline,
      )
      Text(
        text = label,
        style =
          MaterialTheme.typography.labelLarge.copy(
            fontWeight = FontWeight.Black,
            letterSpacing = 1.sp,
          ),
        color = theme.label,
      )
    }
  }
}

@Composable
internal fun TopSongSlideSpotify(
  song: Song?,
  data: WrappedData,
  theme: SpotifySlideTheme,
  isPlaybackPlaying: Boolean,
  onTogglePlay: () -> Unit,
) {
  val title = song?.title ?: "No Song Found"
  val artists = song.wrappedArtistsText
  val playCount = data.topSongStats?.songCountListened ?: 1

  Column(
    modifier = Modifier.fillMaxSize(),
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    Column {
      Text(
        text = "Top Track",
        style =
          MaterialTheme.typography.titleLarge.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            letterSpacing = (-0.5).sp,
          ),
        color = theme.label,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = title,
        style =
          MaterialTheme.typography.displaySmall.copy(
            fontWeight = FontWeight.Black,
            fontSize = 44.sp,
            lineHeight = 46.sp,
            letterSpacing = (-1.5).sp,
          ),
        color = theme.headline,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = artists,
        style =
          MaterialTheme.typography.titleMedium.copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
          ),
        color = theme.bodyText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Box(
      modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
      contentAlignment = Alignment.Center,
    ) {
      WrappedHeroArtworkCard(
        imageUrl = song?.thumbnailUrl,
        contentDescription = title,
        fallbackIconRes = R.drawable.music_note,
        theme = theme,
      )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Text(
        text =
          "You spent ${playCount * 4} minutes with your favorite track, playing it $playCount times, and the pleasure is all theirs.",
        style =
          MaterialTheme.typography.bodyLarge.copy(
            fontSize = 17.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 24.sp,
          ),
        color = theme.bodyText,
      )

      Surface(
        shape = RoundedCornerShape(24.dp),
        color = theme.headline,
        modifier = Modifier.clickable(onClick = onTogglePlay),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          AnimatedEqualizerBars(
            color = theme.background,
            height = 16.dp,
            isPlaying = isPlaybackPlaying,
          )
          Text(
            text = "SOUNDTRACKING REWIND",
            style =
              MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp,
                fontSize = 10.sp,
              ),
            color = theme.background,
          )
          Icon(
            painter = painterResource(if (isPlaybackPlaying) R.drawable.pause else R.drawable.play),
            contentDescription = null,
            tint = theme.background,
            modifier = Modifier.size(14.dp),
          )
        }
      }
    }
  }
}

@Composable
internal fun Top5SongsSlideSpotify(data: WrappedData, theme: SpotifySlideTheme) {
  Column(
    modifier = Modifier.fillMaxSize(),
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    Column {
      SlideSectionTag("HEAVY ROTATION", theme)
      Spacer(modifier = Modifier.height(8.dp))
      SlideDisplayHeadline("Your Top 5 Songs", theme)
    }

    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      data.top5Songs.take(5).forEachIndexed { index, song ->
        WrappedCountdownRow(
          rankIndex = index,
          title = song.title,
          subtitle = song.wrappedArtistsText,
          thumbnailUrl = song.thumbnailUrl,
          thumbnailShape = RoundedCornerShape(8.dp),
          fallbackIconRes = null,
          theme = theme,
        )
      }
    }

    Text(
      text = "Out of everything in your rotation, these five never missed.",
      style =
        MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
      color = theme.bodyText,
    )
  }
}

@Composable
internal fun TopArtistSlideSpotify(data: WrappedData, theme: SpotifySlideTheme) {
  val artist = data.topArtist
  val artistName = artist?.title ?: "No Artist Found"
  val timeMinutes = artist?.timeListened?.let { it / 60000L } ?: data.totalMinutes

  Column(
    modifier = Modifier.fillMaxSize(),
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    Column {
      Text(
        text = "Top Artist",
        style =
          MaterialTheme.typography.titleLarge.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            letterSpacing = (-0.5).sp,
          ),
        color = theme.label,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = artistName,
        style =
          MaterialTheme.typography.displaySmall.copy(
            fontWeight = FontWeight.Black,
            fontSize = 50.sp,
            lineHeight = 52.sp,
            letterSpacing = (-2).sp,
          ),
        color = theme.headline,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Box(
      modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
      contentAlignment = Alignment.Center,
    ) {
      WrappedHeroArtworkCard(
        imageUrl = artist?.thumbnailUrl,
        contentDescription = artistName,
        fallbackIconRes = R.drawable.person,
        theme = theme,
      )
    }

    Text(
      text =
        "You spent $timeMinutes minutes with your favorite artist $artistName, and the pleasure is all theirs.",
      style =
        MaterialTheme.typography.bodyLarge.copy(
          fontSize = 18.sp,
          fontWeight = FontWeight.Medium,
          lineHeight = 26.sp,
        ),
      color = theme.bodyText,
    )
  }
}

@Composable
internal fun Top5ArtistsSlideSpotify(data: WrappedData, theme: SpotifySlideTheme) {
  Column(
    modifier = Modifier.fillMaxSize(),
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    Column {
      SlideSectionTag("CREATOR CIRCLE", theme)
      Spacer(modifier = Modifier.height(8.dp))
      SlideDisplayHeadline("Your Top Artists", theme)
    }

    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      data.top5Artists.take(5).forEachIndexed { index, artist ->
        WrappedCountdownRow(
          rankIndex = index,
          title = artist.title,
          subtitle = "${artist.songCount} songs in rotation",
          thumbnailUrl = artist.thumbnailUrl,
          thumbnailShape = CircleShape,
          fallbackIconRes = R.drawable.person,
          theme = theme,
        )
      }
    }

    Text(
      text = "These creators shaped the sound of your year.",
      style =
        MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
      color = theme.bodyText,
    )
  }
}

@Composable
internal fun MusicalPersonaSlideSpotify(data: WrappedData, theme: SpotifySlideTheme) {
  Column(
    modifier = Modifier.fillMaxSize(),
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    Column {
      SlideSectionTag("LISTENING PERSONA", theme)
      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = data.dominantVibe.uppercase(),
        style =
          MaterialTheme.typography.displaySmall.copy(
            fontWeight = FontWeight.Black,
            fontSize = 44.sp,
            lineHeight = 46.sp,
            letterSpacing = (-1.5).sp,
          ),
        color = theme.headline,
      )
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SpotifyTraitTag("✦ Genre Defier", theme)
        SpotifyTraitTag("✦ Deep Cuts", theme)
        SpotifyTraitTag("✦ High Replay", theme)
      }

      Text(
        text = personaNarrative(data.dominantVibe),
        style =
          MaterialTheme.typography.bodyLarge.copy(
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 26.sp,
          ),
        color = theme.bodyText,
      )

      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        SpotifyRadarMeter("Exploration", 0.98f, theme)
        SpotifyRadarMeter("Diversity", 0.92f, theme)
        SpotifyRadarMeter("Loyalty", 0.85f, theme)
      }
    }

    Text(
      text = "Your listening fingerprint was completely unique.",
      style =
        MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
      color = theme.bodyText,
    )
  }
}

@Composable
internal fun RecapSlideSpotify(
  data: WrappedData,
  theme: SpotifySlideTheme,
  selectedPosterTheme: WrappedPosterTheme,
  onSelectPosterTheme: (WrappedPosterTheme) -> Unit,
  isSaving: Boolean,
  isSaved: Boolean,
  onSavePlaylist: () -> Unit,
  onShare: () -> Unit,
  onReplay: () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxSize(),
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().weight(1f),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Column {
        Text(
          text = "YOUR YEAR IN SOUND",
          style =
            MaterialTheme.typography.labelMedium.copy(
              fontWeight = FontWeight.Black,
              letterSpacing = 2.sp,
              fontSize = 11.sp,
            ),
          color = theme.label,
        )
        Text(
          text = "My Top Songs & Artists",
          style =
            MaterialTheme.typography.headlineMedium.copy(
              fontWeight = FontWeight.Black,
              fontSize = 26.sp,
              lineHeight = 28.sp,
              letterSpacing = (-1).sp,
            ),
          color = theme.headline,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        WrappedRecapHeroTile(
          label = "TOP TRACK",
          title = data.topSong?.title ?: "Various",
          subtitle = data.topSong.wrappedArtistsText,
          thumbnailUrl = data.topSong?.thumbnailUrl,
          fallbackIconRes = R.drawable.music_note,
          theme = theme,
          modifier = Modifier.weight(1f),
        )
        WrappedRecapHeroTile(
          label = "TOP ARTIST",
          title = data.topArtist?.title ?: "Various",
          subtitle = "#1 In Rotation",
          thumbnailUrl = data.topArtist?.thumbnailUrl,
          fallbackIconRes = R.drawable.person,
          theme = theme,
          modifier = Modifier.weight(1f),
        )
      }

      HorizontalDivider(color = Color.White.copy(alpha = 0.15f), thickness = 1.dp)

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        WrappedRecapCountdownColumn(
          header = "MY TOP SONGS",
          entries = data.top5Songs.take(5).map { it.title to it.wrappedArtistsText },
          theme = theme,
          modifier = Modifier.weight(1f),
        )
        WrappedRecapCountdownColumn(
          header = "MY TOP ARTISTS",
          entries =
            data.top5Artists.take(5).mapIndexed { index, artist ->
              artist.title to if (index == 0) "Top Rotation Artist" else "Featured Creator"
            },
          theme = theme,
          modifier = Modifier.weight(1f),
        )
      }

      HorizontalDivider(color = Color.White.copy(alpha = 0.15f), thickness = 1.dp)

      RecapStatsFooter(data = data, theme = theme)
    }

    Spacer(modifier = Modifier.height(6.dp))

    RecapActionControls(
      theme = theme,
      selectedPosterTheme = selectedPosterTheme,
      onSelectPosterTheme = onSelectPosterTheme,
      isSaving = isSaving,
      isSaved = isSaved,
      onSavePlaylist = onSavePlaylist,
      onShare = onShare,
      onReplay = onReplay,
    )
  }
}

@Composable
private fun RecapStatsFooter(data: WrappedData, theme: SpotifySlideTheme) {
  val formattedHours = String.format(Locale.US, "%.1f", data.totalMinutes / 60f)
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column {
      RecapMicroLabel("TOTAL MINUTES", theme.label)
      Text(
        text = "${data.totalMinutes}",
        style =
          MaterialTheme.typography.headlineMedium.copy(
            fontWeight = FontWeight.Black,
            fontSize = 32.sp,
            letterSpacing = (-1).sp,
          ),
        color = theme.headline,
      )
      Text(
        text = "$formattedHours hours of soundtrack",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
        color = theme.bodyText,
      )
    }

    Column(horizontalAlignment = Alignment.End) {
      RecapMicroLabel("SONIC PERSONA", theme.label)
      Text(
        text = data.dominantVibe.uppercase(),
        style =
          MaterialTheme.typography.titleMedium.copy(
            fontWeight = FontWeight.Black,
            fontSize = 16.sp,
          ),
        color = theme.headline,
      )
      Text(
        text = "${data.uniqueSongsCount} tracks • ${data.uniqueArtistsCount} artists",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
        color = theme.bodyText,
      )
    }
  }
}

@Composable
private fun RecapActionControls(
  theme: SpotifySlideTheme,
  selectedPosterTheme: WrappedPosterTheme,
  onSelectPosterTheme: (WrappedPosterTheme) -> Unit,
  isSaving: Boolean,
  isSaved: Boolean,
  onSavePlaylist: () -> Unit,
  onShare: () -> Unit,
  onReplay: () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "POSTER THEME",
        style =
          MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Black,
            fontSize = 7.5.sp,
            letterSpacing = 1.sp,
          ),
        color = Color.White.copy(alpha = 0.5f),
        modifier = Modifier.padding(end = 6.dp),
      )
      WrappedPosterTheme.entries.forEach { posterTheme ->
        val isSelected = posterTheme == selectedPosterTheme
        val borderColor = if (isSelected) Color.White else Color.White.copy(alpha = 0.3f)
        Box(
          modifier =
            Modifier.padding(horizontal = 3.dp)
              .size(22.dp)
              .clip(CircleShape)
              .background(posterTheme.composeBg)
              .border(if (isSelected) 2.dp else 1.dp, borderColor, CircleShape)
              .clickable { onSelectPosterTheme(posterTheme) },
          contentAlignment = Alignment.Center,
        ) {
          Box(
            modifier = Modifier.size(8.dp).clip(CircleShape).background(posterTheme.composeAccent)
          )
        }
      }
    }

    Button(
      onClick = onShare,
      shape = RoundedCornerShape(24.dp),
      colors =
        ButtonDefaults.buttonColors(containerColor = theme.label, contentColor = Color.Black),
      modifier = Modifier.fillMaxWidth().height(44.dp),
    ) {
      Icon(
        painter = painterResource(R.drawable.share),
        contentDescription = null,
        modifier = Modifier.size(15.dp),
        tint = Color.Black,
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = "Share Your Story",
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black),
        color = Color.Black,
      )
    }

    OutlinedButton(
      onClick = onSavePlaylist,
      shape = RoundedCornerShape(24.dp),
      border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
      colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
      modifier = Modifier.fillMaxWidth().height(42.dp),
    ) {
      Icon(
        painter = painterResource(if (isSaved) R.drawable.check else R.drawable.playlist_add),
        contentDescription = null,
        modifier = Modifier.size(15.dp),
        tint = if (isSaved) theme.label else Color.White,
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text =
          when {
            isSaving -> "Saving Playlist…"
            isSaved -> "Saved to Library"
            else -> "Save Rewind Playlist"
          },
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = Color.White,
      )
    }

    TextButton(
      onClick = onReplay,
      modifier = Modifier.fillMaxWidth().height(28.dp),
      contentPadding = PaddingValues(0.dp),
    ) {
      Icon(
        painter = painterResource(R.drawable.replay),
        contentDescription = null,
        tint = Color.White.copy(alpha = 0.7f),
        modifier = Modifier.size(13.dp),
      )
      Spacer(modifier = Modifier.width(5.dp))
      Text(
        text = "Replay Experience",
        color = Color.White.copy(alpha = 0.7f),
        style = MaterialTheme.typography.labelMedium,
      )
    }
  }
}

@Composable
private fun SlideSectionTag(text: String, theme: SpotifySlideTheme) {
  Text(
    text = text,
    style =
      MaterialTheme.typography.labelMedium.copy(
        fontWeight = FontWeight.Black,
        letterSpacing = 2.sp,
        fontSize = 13.sp,
      ),
    color = theme.label,
  )
}

@Composable
private fun SlideDisplayHeadline(text: String, theme: SpotifySlideTheme) {
  Text(
    text = text,
    style =
      MaterialTheme.typography.displaySmall.copy(
        fontWeight = FontWeight.Black,
        fontSize = 40.sp,
        lineHeight = 42.sp,
        letterSpacing = (-1.5).sp,
      ),
    color = theme.headline,
  )
}

@Composable
private fun RecapMicroLabel(text: String, color: Color) {
  Text(
    text = text,
    style =
      MaterialTheme.typography.labelSmall.copy(
        fontSize = 9.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = 1.2.sp,
      ),
    color = color,
  )
}
