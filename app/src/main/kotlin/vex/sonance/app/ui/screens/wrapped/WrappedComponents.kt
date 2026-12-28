package vex.sonance.app.ui.screens.wrapped

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import vex.sonance.app.R

@Composable
internal fun WrappedLoadingView() {
  Box(
    modifier = Modifier.fillMaxSize().background(Color(0xFF0A0A0E)),
    contentAlignment = Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      CircularProgressIndicator(
        color = Color(0xFF00F5D4),
        strokeWidth = 3.dp,
        modifier = Modifier.size(44.dp),
      )
      Spacer(modifier = Modifier.height(20.dp))
      Text(
        text = "Synthesizing your year in music…",
        color = Color.White.copy(alpha = 0.85f),
        style =
          MaterialTheme.typography.bodyLarge.copy(
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.3.sp,
          ),
      )
    }
  }
}

@Composable
internal fun InsufficientDataView(
  state: WrappedUiState.InsufficientData,
  onTryAllTime: () -> Unit,
  onBack: () -> Unit,
) {
  Box(
    modifier =
      Modifier.fillMaxSize().background(Color(0xFF0A0A0E)).systemBarsPadding().padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Image(
        painter = painterResource(R.drawable.ic_launcher_nobg),
        contentDescription = "Sonance",
        colorFilter = ColorFilter.tint(Color(0xFF00F5D4)),
        modifier = Modifier.size(64.dp),
      )

      Spacer(modifier = Modifier.height(24.dp))

      Text(
        text = "MORE MUSIC NEEDED",
        style =
          MaterialTheme.typography.titleMedium.copy(
            fontWeight = FontWeight.Black,
            letterSpacing = 2.sp,
            fontSize = 14.sp,
          ),
        color = Color(0xFF00F5D4),
      )

      Spacer(modifier = Modifier.height(10.dp))

      Text(
        text = "Keep Listening",
        style =
          MaterialTheme.typography.headlineLarge.copy(
            fontWeight = FontWeight.Black,
            fontSize = 32.sp,
          ),
        color = Color.White,
      )

      Spacer(modifier = Modifier.height(12.dp))

      Text(
        text =
          "You've played ${state.songsPlayed} songs so far. Listen to at least ${state.minSongsRequired} tracks to unlock your personalized Sonance Rewind story.",
        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
        color = Color.White.copy(alpha = 0.7f),
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(28.dp))

      Button(
        onClick = onTryAllTime,
        shape = RoundedCornerShape(24.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = Color(0xFF00F5D4),
            contentColor = Color(0xFF0A0A0E),
          ),
        modifier = Modifier.fillMaxWidth().height(48.dp),
      ) {
        Text(
          text = "View All-Time Stats",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black),
        )
      }

      Spacer(modifier = Modifier.height(12.dp))

      TextButton(onClick = onBack) {
        Text(
          text = "Go Back",
          color = Color.White.copy(alpha = 0.7f),
          style = MaterialTheme.typography.labelMedium,
        )
      }
    }
  }
}

@Composable
internal fun WrappedStoryProgressBar(
  slideCount: Int,
  currentSlide: Int,
  slideProgress: Float,
  theme: SpotifySlideTheme,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    repeat(slideCount) { index ->
      val progress =
        when {
          index < currentSlide -> 1f
          index == currentSlide -> slideProgress
          else -> 0f
        }
      Box(
        modifier =
          Modifier.weight(1f)
            .height(3.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(theme.headline.copy(alpha = 0.25f))
      ) {
        Box(
          modifier = Modifier.fillMaxHeight().fillMaxWidth(progress).background(theme.progressColor)
        )
      }
    }
  }
}

@Composable
internal fun WrappedStoryHeaderBar(
  yearLabel: String,
  theme: SpotifySlideTheme,
  isPlaybackPlaying: Boolean,
  onCycleRange: () -> Unit,
  onToggleAudio: () -> Unit,
  onClose: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Image(
        painter = painterResource(R.drawable.ic_launcher_nobg),
        contentDescription = "Sonance Logo",
        colorFilter = ColorFilter.tint(theme.logoTint),
        modifier = Modifier.size(24.dp),
      )
      Text(
        text = "Sonance",
        style =
          MaterialTheme.typography.titleMedium.copy(
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.5).sp,
            fontSize = 17.sp,
          ),
        color = theme.logoTint,
      )
      Box(
        modifier =
          Modifier.clip(RoundedCornerShape(12.dp))
            .background(theme.headline.copy(alpha = 0.16f))
            .clickable(onClick = onCycleRange)
            .padding(horizontal = 9.dp, vertical = 3.dp)
      ) {
        Text(
          text = yearLabel,
          style =
            MaterialTheme.typography.labelSmall.copy(
              fontWeight = FontWeight.Black,
              fontSize = 10.sp,
            ),
          color = theme.headline,
        )
      }
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      StoryHeaderCircleButton(
        iconRes = if (isPlaybackPlaying) R.drawable.volume_up else R.drawable.volume_off,
        contentDescription =
          if (isPlaybackPlaying) "Mute Background Music" else "Play Background Music",
        theme = theme,
        onClick = onToggleAudio,
      )
      StoryHeaderCircleButton(
        iconRes = R.drawable.close,
        contentDescription = "Close",
        theme = theme,
        onClick = onClose,
      )
    }
  }
}

@Composable
private fun StoryHeaderCircleButton(
  @DrawableRes iconRes: Int,
  contentDescription: String,
  theme: SpotifySlideTheme,
  onClick: () -> Unit,
) {
  Box(
    modifier =
      Modifier.size(34.dp)
        .clip(CircleShape)
        .background(theme.headline.copy(alpha = 0.16f))
        .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      painter = painterResource(iconRes),
      contentDescription = contentDescription,
      tint = theme.headline,
      modifier = Modifier.size(16.dp),
    )
  }
}

@Composable
internal fun WrappedHeroArtworkCard(
  imageUrl: String?,
  contentDescription: String?,
  @DrawableRes fallbackIconRes: Int,
  theme: SpotifySlideTheme,
  cornerRadius: Dp = 14.dp,
  isBrandLogoFallback: Boolean = false,
) {
  val shape = RoundedCornerShape(cornerRadius)
  Box(
    modifier = Modifier.size(240.dp).clip(shape).background(theme.cardSurface).shadow(16.dp, shape),
    contentAlignment = Alignment.Center,
  ) {
    if (!imageUrl.isNullOrBlank()) {
      AsyncImage(
        model = imageUrl,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    } else if (isBrandLogoFallback) {
      Image(
        painter = painterResource(fallbackIconRes),
        contentDescription = contentDescription,
        colorFilter = ColorFilter.tint(theme.headline),
        modifier = Modifier.size(72.dp),
      )
    } else {
      Icon(
        painter = painterResource(fallbackIconRes),
        contentDescription = contentDescription,
        tint = theme.headline,
        modifier = Modifier.size(64.dp),
      )
    }
  }
}

@Composable
internal fun WrappedCountdownRow(
  rankIndex: Int,
  title: String,
  subtitle: String,
  thumbnailUrl: String?,
  thumbnailShape: Shape,
  @DrawableRes fallbackIconRes: Int?,
  theme: SpotifySlideTheme,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(if (rankIndex == 0) theme.cardSurface else Color.Transparent)
        .padding(horizontal = 8.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      text = "0${rankIndex + 1}",
      style =
        MaterialTheme.typography.titleLarge.copy(
          fontWeight = FontWeight.Black,
          fontSize = 26.sp,
          letterSpacing = (-1).sp,
        ),
      color = if (rankIndex == 0) theme.headline else theme.label,
    )

    Box(
      modifier = Modifier.size(46.dp).clip(thumbnailShape).background(theme.cardSurface),
      contentAlignment = Alignment.Center,
    ) {
      if (!thumbnailUrl.isNullOrBlank()) {
        AsyncImage(
          model = thumbnailUrl,
          contentDescription = title,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      } else if (fallbackIconRes != null) {
        Icon(
          painter = painterResource(fallbackIconRes),
          contentDescription = null,
          tint = theme.headline.copy(alpha = 0.72f),
          modifier = Modifier.size(22.dp),
        )
      }
    }

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style =
          MaterialTheme.typography.titleMedium.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
          ),
        color = theme.headline,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
        color = theme.bodyText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
internal fun WrappedRecapHeroTile(
  label: String,
  title: String,
  subtitle: String,
  thumbnailUrl: String?,
  @DrawableRes fallbackIconRes: Int,
  theme: SpotifySlideTheme,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Box(
      modifier =
        Modifier.size(50.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(Color.White.copy(alpha = 0.12f)),
      contentAlignment = Alignment.Center,
    ) {
      if (!thumbnailUrl.isNullOrBlank()) {
        AsyncImage(
          model = thumbnailUrl,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        Icon(
          painter = painterResource(fallbackIconRes),
          contentDescription = null,
          tint = theme.headline,
          modifier = Modifier.size(24.dp),
        )
      }
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = label,
        style =
          MaterialTheme.typography.labelSmall.copy(
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.sp,
          ),
        color = theme.label,
      )
      Text(
        text = title,
        style =
          MaterialTheme.typography.bodyMedium.copy(
            fontWeight = FontWeight.Black,
            fontSize = 13.5.sp,
          ),
        color = theme.headline,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
        color = theme.bodyText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
internal fun WrappedRecapCountdownColumn(
  header: String,
  entries: List<Pair<String, String>>,
  theme: SpotifySlideTheme,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(
      text = header,
      style =
        MaterialTheme.typography.labelSmall.copy(
          fontSize = 10.sp,
          fontWeight = FontWeight.Black,
          letterSpacing = 1.2.sp,
        ),
      color = theme.label,
    )
    entries.forEachIndexed { index, (title, subtitle) ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "0${index + 1}",
          style =
            MaterialTheme.typography.labelSmall.copy(
              fontSize = 12.sp,
              fontWeight = FontWeight.Black,
            ),
          color = if (index == 0) theme.label else Color.White.copy(alpha = 0.6f),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = title,
            style =
              MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                lineHeight = 16.sp,
              ),
            color = theme.headline,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = theme.bodyText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
internal fun SpotifyStatPill(text: String, theme: SpotifySlideTheme) {
  WrappedBadgeChip(text = text, theme = theme, bgAlpha = 0.12f, fontWeight = FontWeight.Bold)
}

@Composable
internal fun SpotifyTraitTag(text: String, theme: SpotifySlideTheme) {
  WrappedBadgeChip(text = text, theme = theme, bgAlpha = 0.15f, fontWeight = FontWeight.Black)
}

@Composable
private fun WrappedBadgeChip(
  text: String,
  theme: SpotifySlideTheme,
  bgAlpha: Float,
  fontWeight: FontWeight,
) {
  Box(
    modifier =
      Modifier.clip(RoundedCornerShape(12.dp))
        .background(theme.headline.copy(alpha = bgAlpha))
        .padding(horizontal = 10.dp, vertical = 6.dp)
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = fontWeight),
      color = theme.headline,
    )
  }
}

@Composable
internal fun SpotifyRadarMeter(name: String, ratio: Float, theme: SpotifySlideTheme) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = name,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = theme.headline,
      )
      Text(
        text = "${(ratio * 100).toInt()}%",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
        color = theme.headline,
      )
    }
    Spacer(modifier = Modifier.height(4.dp))
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(8.dp)
          .clip(RoundedCornerShape(4.dp))
          .background(theme.headline.copy(alpha = 0.15f))
    ) {
      Box(
        modifier =
          Modifier.fillMaxHeight()
            .fillMaxWidth(ratio)
            .clip(RoundedCornerShape(4.dp))
            .background(theme.headline)
      )
    }
  }
}

@Composable
internal fun AnimatedEqualizerBars(
  color: Color,
  height: Dp = 16.dp,
  isPlaying: Boolean = true,
) {
  val infiniteTransition = rememberInfiniteTransition(label = "EQBars")
  val bar1 by
    infiniteTransition.animateFloat(
      0.3f,
      1.0f,
      infiniteRepeatable(tween(450, easing = LinearEasing), RepeatMode.Reverse),
      label = "b1",
    )
  val bar2 by
    infiniteTransition.animateFloat(
      0.6f,
      0.2f,
      infiniteRepeatable(tween(380, easing = LinearEasing), RepeatMode.Reverse),
      label = "b2",
    )
  val bar3 by
    infiniteTransition.animateFloat(
      0.2f,
      0.9f,
      infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse),
      label = "b3",
    )
  val bar4 by
    infiniteTransition.animateFloat(
      0.8f,
      0.4f,
      infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
      label = "b4",
    )

  Row(
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.Bottom,
    modifier = Modifier.height(height),
  ) {
    listOf(bar1, bar2, bar3, bar4).forEach { scale ->
      Box(
        modifier =
          Modifier.width(3.dp)
            .fillMaxHeight(if (isPlaying) scale else 0.25f)
            .clip(RoundedCornerShape(1.5.dp))
            .background(color)
      )
    }
  }
}
