package vex.sonance.app.ui.component

import android.annotation.SuppressLint
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.palette.graphics.Palette
import coil3.compose.rememberAsyncImagePainter
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vex.sonance.app.R
import vex.sonance.app.models.MediaMetadata

@Composable
fun rememberAdjustedFontSize(
  text: String,
  maxWidth: Dp,
  maxHeight: Dp,
  density: Density,
  initialFontSize: TextUnit = 20.sp,
  minFontSize: TextUnit = 14.sp,
  style: TextStyle = TextStyle.Default,
  textMeasurer: TextMeasurer? = null,
): TextUnit {
  val measurer = textMeasurer ?: rememberTextMeasurer()

  var calculatedFontSize by
    remember(text, maxWidth, maxHeight, style, density) {
      val initialSize =
        when {
          text.length < 50 -> initialFontSize
          text.length < 100 -> (initialFontSize.value * 0.8f).sp
          text.length < 200 -> (initialFontSize.value * 0.6f).sp
          else -> (initialFontSize.value * 0.5f).sp
        }
      mutableStateOf(initialSize)
    }

  LaunchedEffect(text, maxWidth, maxHeight) {
    if (text.isBlank()) {
      calculatedFontSize = minFontSize
      return@LaunchedEffect
    }

    val targetWidthPx = with(density) { maxWidth.toPx() * 0.92f }
    val targetHeightPx = with(density) { maxHeight.toPx() * 0.92f }

    val quickScale =
      when {
        text.length < 20 -> 1.1f
        text.length < 30 -> 0.9f
        else -> null
      }
    if (quickScale != null) {
      val candidateSize = (initialFontSize.value * quickScale).sp
      if (
        fitsWithinBounds(
          measurer,
          text,
          style.copy(fontSize = candidateSize),
          targetWidthPx,
          targetHeightPx,
        )
      ) {
        calculatedFontSize = candidateSize
        return@LaunchedEffect
      }
    }

    calculatedFontSize =
      findBestFittingFontSize(
          measurer = measurer,
          text = text,
          style = style,
          minSize = minFontSize.value,
          maxSize = initialFontSize.value,
          targetWidthPx = targetWidthPx,
          targetHeightPx = targetHeightPx,
        )
        .coerceAtLeast(minFontSize.value)
        .sp
  }

  return calculatedFontSize
}

private fun fitsWithinBounds(
  measurer: TextMeasurer,
  text: String,
  style: TextStyle,
  targetWidthPx: Float,
  targetHeightPx: Float,
): Boolean {
  val result = measurer.measure(text = AnnotatedString(text), style = style)
  return result.size.width <= targetWidthPx && result.size.height <= targetHeightPx
}

private fun findBestFittingFontSize(
  measurer: TextMeasurer,
  text: String,
  style: TextStyle,
  minSize: Float,
  maxSize: Float,
  targetWidthPx: Float,
  targetHeightPx: Float,
): Float {
  var low = minSize
  var high = maxSize
  var bestFit = minSize
  repeat(20) {
    if (low > high) return bestFit
    val mid = (low + high) / 2f
    if (
      fitsWithinBounds(measurer, text, style.copy(fontSize = mid.sp), targetWidthPx, targetHeightPx)
    ) {
      bestFit = mid
      low = mid + 0.5f
    } else {
      high = mid - 0.5f
    }
  }
  return bestFit
}

enum class LyricsBackgroundStyle {
  SOLID,
  BLUR,
  GRADIENT,
}

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun LyricsImageCard(
  lyricText: String,
  mediaMetadata: MediaMetadata,
  darkBackground: Boolean = true,
  backgroundColor: Color? = null,
  backgroundStyle: LyricsBackgroundStyle = LyricsBackgroundStyle.SOLID,
  textColor: Color? = null,
  secondaryTextColor: Color? = null,
  textAlign: TextAlign = TextAlign.Center,
) {
  val context = LocalContext.current
  val density = LocalDensity.current
  val cardCornerRadius = 20.dp

  val defaultBgColor = if (darkBackground) Color(0xFF121212) else Color(0xFFF5F5F5)
  val backgroundSolidColor = backgroundColor ?: defaultBgColor
  val mainTextColor = textColor ?: if (darkBackground) Color.White else Color.Black
  val secondaryColor =
    secondaryTextColor
      ?: if (darkBackground) Color.White.copy(alpha = 0.7f) else Color.Black.copy(alpha = 0.7f)

  val painter =
    rememberAsyncImagePainter(
      ImageRequest.Builder(context).data(mediaMetadata.thumbnailUrl).crossfade(false).build()
    )

  var gradientBrush by remember { mutableStateOf<Brush?>(null) }
  if (backgroundStyle == LyricsBackgroundStyle.GRADIENT) {
    LaunchedEffect(mediaMetadata.thumbnailUrl) {
      gradientBrush = extractCardGradient(context, mediaMetadata.thumbnailUrl, defaultBgColor)
    }
  }

  Box(
    modifier = Modifier.background(Color.Black).fillMaxSize(),
    contentAlignment = Alignment.Center,
  ) {
    LyricsCardBackground(
      backgroundStyle = backgroundStyle,
      backgroundSolidColor = backgroundSolidColor,
      gradientBrush = gradientBrush,
      painter = painter,
    )

    Box(modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(cardCornerRadius))) {
      LyricsCardBackground(
        backgroundStyle = backgroundStyle,
        backgroundSolidColor = backgroundSolidColor,
        gradientBrush = gradientBrush,
        painter = painter,
      )

      Box(
        modifier =
          Modifier.fillMaxSize()
            .border(1.dp, mainTextColor.copy(alpha = 0.09f), RoundedCornerShape(cardCornerRadius))
      )

      Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        LyricsCardHeader(
          painter = painter,
          title = mediaMetadata.title,
          artists = mediaMetadata.artists.joinToString { it.name },
          mainTextColor = mainTextColor,
          secondaryColor = secondaryColor,
        )

        BoxWithConstraints(
          modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 6.dp),
          contentAlignment =
            when (textAlign) {
              TextAlign.Left,
              TextAlign.Start -> Alignment.CenterStart
              TextAlign.Right,
              TextAlign.End -> Alignment.CenterEnd
              else -> Alignment.Center
            },
        ) {
          val textStyle =
            TextStyle(
              color = mainTextColor,
              fontWeight = FontWeight.Bold,
              textAlign = textAlign,
              letterSpacing = 0.005.em,
            )
          val textMeasurer = rememberTextMeasurer()
          val initialSize =
            when {
              lyricText.length < 50 -> 24.sp
              lyricText.length < 100 -> 20.sp
              lyricText.length < 200 -> 17.sp
              lyricText.length < 300 -> 15.sp
              else -> 13.sp
            }
          val dynamicFontSize =
            rememberAdjustedFontSize(
              text = lyricText,
              maxWidth = maxWidth - 8.dp,
              maxHeight = maxHeight - 8.dp,
              density = density,
              initialFontSize = initialSize,
              minFontSize = 18.sp,
              style = textStyle,
              textMeasurer = textMeasurer,
            )

          Text(
            text = lyricText,
            style =
              textStyle.copy(
                fontSize = dynamicFontSize,
                lineHeight = dynamicFontSize.value.sp * 1.2f,
              ),
            overflow = TextOverflow.Ellipsis,
            textAlign = textAlign,
            modifier = Modifier.fillMaxWidth(),
          )
        }

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
          Image(
            painter = painterResource(id = R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.size(22.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = context.getString(R.string.app_name),
            color = secondaryColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
  }
}

@Composable
private fun LyricsCardBackground(
  backgroundStyle: LyricsBackgroundStyle,
  backgroundSolidColor: Color,
  gradientBrush: Brush?,
  painter: Painter,
) {
  Box(modifier = Modifier.fillMaxSize()) {
    when (backgroundStyle) {
      LyricsBackgroundStyle.SOLID -> {
        Box(modifier = Modifier.fillMaxSize().background(backgroundSolidColor))
      }
      LyricsBackgroundStyle.BLUR -> {
        Image(
          painter = painter,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize().blur(50.dp).background(Color.Black.copy(alpha = 0.3f)),
        )
      }
      LyricsBackgroundStyle.GRADIENT -> {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(
                gradientBrush
                  ?: Brush.linearGradient(listOf(backgroundSolidColor, backgroundSolidColor))
              )
        )
      }
    }
  }
}

@Composable
private fun LyricsCardHeader(
  painter: Painter,
  title: String,
  artists: String,
  mainTextColor: Color,
  secondaryColor: Color,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
  ) {
    Image(
      painter = painter,
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.size(64.dp)
          .clip(RoundedCornerShape(3.dp))
          .border(1.dp, mainTextColor.copy(alpha = 0.16f), RoundedCornerShape(3.dp)),
    )
    Spacer(modifier = Modifier.width(16.dp))
    Column(
      verticalArrangement = Arrangement.Center,
      horizontalAlignment = Alignment.Start,
      modifier = Modifier.weight(1f),
    ) {
      Text(
        text = title,
        color = mainTextColor,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(bottom = 2.dp),
      )
      Text(
        text = artists,
        color = secondaryColor,
        fontSize = 16.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

private suspend fun extractCardGradient(
  context: android.content.Context,
  thumbnailUrl: String?,
  defaultBgColor: Color,
): Brush? =
  withContext(Dispatchers.IO) {
    try {
      val req = ImageRequest.Builder(context).data(thumbnailUrl).allowHardware(false).build()
      val bmp = context.imageLoader.execute(req).image?.toBitmap() ?: return@withContext null
      val palette = Palette.from(bmp).generate()
      val vibrant = palette.getVibrantColor(defaultBgColor.toArgb())
      val darkVibrant = palette.getDarkVibrantColor(defaultBgColor.toArgb())
      Brush.linearGradient(
        colors = listOf(Color(vibrant), Color(darkVibrant)),
        tileMode = TileMode.Clamp,
      )
    } catch (_: Exception) {
      null
    }
  }
